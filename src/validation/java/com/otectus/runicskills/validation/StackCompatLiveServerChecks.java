package com.otectus.runicskills.validation;

import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.common.inventory.VillagerTradePricing;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.mixin.RunicSkillsMixinPlugin;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Opt-in dedicated/integrated server probe for Runic Skills 2.4.9 stack-representation,
 * provider-transition persistence, and currency compatibility validation on Forge 1.20.1.
 * Compiled ONLY into {@code productionValidationJar}; never shipped in release JARs.
 * Activated strictly via {@code -Drunicskills.stackCompatLive=true}.
 */
@Mod.EventBusSubscriber(modid = "runicskills_validation")
public final class StackCompatLiveServerChecks {
    private static final UUID TRANSITION_UUID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private StackCompatLiveServerChecks() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("runicskills.stackCompatLive")) return;
        MinecraftServer server = event.getServer();
        var decision = StackRepresentationProvider.decision();
        Map<String, Object> report = new LinkedHashMap<>();
        List<String> failures = new ArrayList<>();
        report.put("loader", decision.loader());
        report.put("minecraft", decision.minecraftVersion());
        report.put("provider", decision.provider().name());
        report.put("primaryOwnerModId", decision.primaryOwnerModId());
        report.put("primaryOwnerLabel", decision.primaryOwnerLabel());
        report.put("grantsPackMuleCapacity", decision.grantsPackMuleCapacity());
        report.put("ownsSaveCountWrites", decision.ownsSaveCountWrites());
        report.put("ownsOrdinaryPacketCounts", decision.ownsOrdinaryPacketCounts());
        report.put("ownsCreativePlacement", decision.ownsCreativePlacement());
        report.put("boundKnown", decision.boundKnown());
        report.put("maxRepresentableCount", decision.boundKnown() ? decision.maxRepresentableCount() : "unknown");
        report.put("wireSignature", decision.wireSignature());
        report.put("safeDecodePath", decision.safeDecodePath());
        report.put("resolutionFailed", decision.resolutionFailed());
        report.put("detail", decision.detail());
        Map<String, String> hooks = new LinkedHashMap<>();
        for (String name : new String[]{"MixItemStackCount", "MixFriendlyByteBuf",
                "MixPackMulePacketListener", "MixPackMuleMenu", "MixInvWrapper"}) {
            hooks.put(name, RunicSkillsMixinPlugin.stackMixinStatus(name));
        }
        report.put("hooks", hooks);
        report.put("loadedMods", ModList.get().getMods().stream()
                .map(m -> m.getModId() + "@" + m.getVersion()).sorted().toList());

        try {
            ServerPlayer haggler = makePlayer(server, TRANSITION_UUID, "StackTransitionTester");
            var cap = SkillCapability.get(haggler);
            int targetLevel = Math.max(32, HandlerCommonConfig.HANDLER.instance().packMuleRank3RequiredLevel);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), targetLevel);
            cap.setPerkRank(RegistryPerks.PACK_MULE.get(), 3);
            cap.setSkillLevel(RegistryPerks.HAGGLER.get().getSkill(), 32);
            cap.setPerkRank(RegistryPerks.HAGGLER.get(), 1);

            Map<String, Object> checks = new LinkedHashMap<>();
            checks.put("learnedPackMuleRank", PlayerStackPolicy.learnedRank(haggler));
            checks.put("effectivePackMuleRank", PlayerStackPolicy.rank(haggler));
            checks.put("packMuleDisabled", RegistryPerks.isDisabled(RegistryPerks.PACK_MULE.get()));
            checks.put("enabledPerksInBudget", RegistryPerks.countEnabledPerks(cap));
            checks.put("stoneCapacity", PlayerStackPolicy.capacity(haggler, new ItemStack(Items.STONE)));
            checks.put("invWrapperLimitSlot0", new PlayerInvWrapper(haggler.getInventory()).getSlotLimit(0));

            if (decision.grantsPackMuleCapacity()) {
                if (PlayerStackPolicy.rank(haggler) != 3) failures.add("Expected effective rank 3 under RUNIC");
                if (PlayerStackPolicy.capacity(haggler, new ItemStack(Items.STONE)) != 256)
                    failures.add("Expected stone capacity 256 under RUNIC");
            } else {
                if (PlayerStackPolicy.learnedRank(haggler) != 3) failures.add("Learned Pack Mule rank lost when deferred");
                if (PlayerStackPolicy.rank(haggler) != 0) failures.add("Effective Pack Mule rank not 0 when deferred");
                if (!RegistryPerks.isDisabled(RegistryPerks.PACK_MULE.get()))
                    failures.add("Pack Mule not marked disabled when deferred");
                if (RegistryPerks.countEnabledPerks(cap) != 1)
                    failures.add("Deferred Pack Mule counted toward perk budget: " + RegistryPerks.countEnabledPerks(cap));
            }

            // Packet framing check (always safe for counts within current provider bound)
            int testWireCount = decision.grantsPackMuleCapacity() ? 256 : Math.min(99, decision.boundKnown() ? decision.maxRepresentableCount() : 64);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                ItemStack wired = new ItemStack(Items.COBBLESTONE, testWireCount);
                wired.setHoverName(Component.literal("WireProbe"));
                buf.writeItemStack(wired, false);
                buf.writeUtf("tail_ok");
                ItemStack decoded = buf.readItem();
                String tail = buf.readUtf();
                checks.put("wireTestCount", testWireCount);
                checks.put("wireDecodedCount", decoded.getCount());
                checks.put("wireTailOk", "tail_ok".equals(tail) && buf.readableBytes() == 0);
                if (decoded.getCount() != testWireCount || !"tail_ok".equals(tail) || buf.readableBytes() != 0) {
                    failures.add("Wire round-trip mismatch: expected=" + testWireCount + " got=" + decoded.getCount() + " tail=" + tail);
                }
            } finally {
                buf.release();
            }

            // Numismatic Overhaul currency & Haggler multi-customer check (when installed)
            Item bronze = ForgeRegistries.ITEMS.getValue(new ResourceLocation("numismaticoverhaul", "bronze_coin"));
            Item silver = ForgeRegistries.ITEMS.getValue(new ResourceLocation("numismaticoverhaul", "silver_coin"));
            Item gold = ForgeRegistries.ITEMS.getValue(new ResourceLocation("numismaticoverhaul", "gold_coin"));
            Item bag = ForgeRegistries.ITEMS.getValue(new ResourceLocation("numismaticoverhaul", "money_bag"));
            if (bronze != null && bronze != Items.AIR && silver != null && silver != Items.AIR) {
                Map<String, Object> numis = new LinkedHashMap<>();
                ItemStack bronzeStack = new ItemStack(bronze, 1);
                ItemStack silverStack = new ItemStack(silver, 1);
                ItemStack goldStack = gold != null && gold != Items.AIR ? new ItemStack(gold, 1) : ItemStack.EMPTY;
                ItemStack bagStack = bag != null && bag != Items.AIR ? new ItemStack(bag, 1) : ItemStack.EMPTY;
                numis.put("bronzeMax", bronzeStack.getMaxStackSize());
                numis.put("bronzeEligible", PlayerStackPolicy.eligible(bronzeStack));
                numis.put("silverEligible", PlayerStackPolicy.eligible(silverStack));
                numis.put("goldEligible", !goldStack.isEmpty() && PlayerStackPolicy.eligible(goldStack));
                numis.put("bagEligible", !bagStack.isEmpty() && PlayerStackPolicy.eligible(bagStack));
                if (PlayerStackPolicy.eligible(bronzeStack) || PlayerStackPolicy.eligible(silverStack)
                        || (!goldStack.isEmpty() && PlayerStackPolicy.eligible(goldStack))
                        || (!bagStack.isEmpty() && PlayerStackPolicy.eligible(bagStack))) {
                    failures.add("Numismatic currency item marked Pack Mule eligible");
                }
                Villager v = EntityType.VILLAGER.create(server.overworld());
                if (v != null) {
                    MerchantOffer offer = new MerchantOffer(new ItemStack(silver, 1), ItemStack.EMPTY,
                            new ItemStack(Items.DIAMOND, 1), 10, 1, 0.05F);
                    v.getOffers().clear();
                    v.getOffers().add(offer);
                    long before = VillagerTradePricing.readCurrencyStackValue(offer.getCostA());
                    Method update = ObfuscationReflectionHelper.findMethod(Villager.class, "m_35540_", Player.class);
                    Method reset = ObfuscationReflectionHelper.findMethod(Villager.class, "m_35519_");
                    update.invoke(v, haggler);
                    long afterHaggler = VillagerTradePricing.readCurrencyStackValue(offer.getCostA());
                    reset.invoke(v);
                    ServerPlayer plain = makePlayer(server, UUID.fromString("22222222-3333-4444-5555-666666666666"), "PlainCustomer");
                    update.invoke(v, plain);
                    long afterSecondCustomer = VillagerTradePricing.readCurrencyStackValue(offer.getCostA());
                    numis.put("tradeBefore", before);
                    numis.put("tradeAfterHaggler", afterHaggler);
                    numis.put("tradeAfterSecondCustomer", afterSecondCustomer);
                    if (before > 0 && afterHaggler >= before) {
                        failures.add("Haggler did not discount Numismatic offer: before=" + before + " after=" + afterHaggler);
                    }
                    if (before > 0 && afterSecondCustomer != before) {
                        failures.add("Second customer leaked Haggler discount: before=" + before + " second=" + afterSecondCustomer);
                    }
                }
                checks.put("numismatic", numis);
            }

            // Provider-transition real-disk save/load test
            String phase = System.getProperty("runicskills.stackCompatTransition", "");
            if (!phase.isEmpty()) {
                Path datPath = server.getServerDirectory().toPath().resolve("transition-player.dat");
                Map<String, Object> trans = new LinkedHashMap<>();
                trans.put("phase", phase);
                if ("write".equals(phase)) {
                    ItemStack cobble = new ItemStack(Items.COBBLESTONE, 256);
                    cobble.setHoverName(Component.literal("Named 256 Cargo"));
                    ItemStack planks = new ItemStack(Items.OAK_PLANKS, 192);
                    haggler.getInventory().setItem(0, cobble);
                    haggler.getInventory().setItem(1, planks);
                    CompoundTag saved = haggler.saveWithoutId(new CompoundTag());
                    NbtIo.writeCompressed(saved, datPath.toFile());
                    trans.put("wroteCobble", 256);
                    trans.put("wrotePlanks", 192);
                } else if ("load_and_save".equals(phase) || "verify_rollback".equals(phase)) {
                    CompoundTag loadedTag = NbtIo.readCompressed(datPath.toFile());
                    ServerPlayer loaded = makePlayer(server, TRANSITION_UUID, "StackTransitionTester");
                    loaded.load(loadedTag);
                    InventoryReconciliation.restore(loaded);
                    if ("verify_rollback".equals(phase)) {
                        InventoryReconciliation.retryUnresolved(loaded, false);
                    }
                    int invCobble = countItem(loaded, Items.COBBLESTONE);
                    int invPlanks = countItem(loaded, Items.OAK_PLANKS);
                    int pending = InventoryReconciliation.pendingRecoveryCount(loaded);
                    int unresolved = InventoryReconciliation.unresolvedCount(loaded);
                    int learned = PlayerStackPolicy.learnedRank(loaded);
                    int effective = PlayerStackPolicy.rank(loaded);
                    trans.put("invCobble", invCobble);
                    trans.put("invPlanks", invPlanks);
                    trans.put("pendingRecoveryEntries", pending);
                    trans.put("unresolvedEntries", unresolved);
                    trans.put("learnedRank", learned);
                    trans.put("effectiveRank", effective);
                    if (learned != 3) failures.add("Transition lost learned Pack Mule rank: " + learned);
                    if ("verify_rollback".equals(phase)) {
                        if (invCobble != 256 || invPlanks != 192) {
                            failures.add("Rollback item mismatch: cobble=" + invCobble + " planks=" + invPlanks
                                    + " pending=" + pending + " unresolved=" + unresolved);
                        }
                    } else {
                        // In foreign provider phase, either full items live in inventory or overflow entered recovery/unresolved
                        if (invCobble + pending + unresolved == 0 || (invCobble < 256 && pending == 0 && unresolved == 0)) {
                            failures.add("Transition lost cobble items: inv=" + invCobble + " pending=" + pending + " unresolved=" + unresolved);
                        }
                        if (invPlanks < 192 && pending == 0 && unresolved == 0) {
                            failures.add("Transition lost planks items: inv=" + invPlanks + " pending=" + pending + " unresolved=" + unresolved);
                        }
                    }
                    CompoundTag reSaved = loaded.saveWithoutId(new CompoundTag());
                    NbtIo.writeCompressed(reSaved, datPath.toFile());
                }
                checks.put("transition", trans);
            }

            report.put("checks", checks);
        } catch (Throwable t) {
            failures.add("Exception during live checks: " + t.getClass().getName() + ": " + t.getMessage());
            RunicSkills.getLOGGER().error("STACK_COMPAT_LIVE check threw", t);
        }

        report.put("failures", failures);
        report.put("passed", failures.isEmpty());
        try {
            Path out = server.getServerDirectory().toPath().resolve("stack-compat-report.json");
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n",
                    StandardCharsets.UTF_8);
            RunicSkills.getLOGGER().info("STACK_COMPAT_LIVE {} wrote {}", failures.isEmpty() ? "PASS" : "FAIL", out);
        } catch (Exception e) {
            RunicSkills.getLOGGER().error("STACK_COMPAT_LIVE failed to write report", e);
        }
        if (Boolean.getBoolean("runicskills.stackCompatAutoStop")) {
            server.halt(false);
        }
    }

    private static ServerPlayer makePlayer(MinecraftServer server, UUID id, String name) {
        ServerLevel level = server.overworld();
        ServerPlayer player = new ServerPlayer(server, level, new GameProfile(id, name));
        Connection conn = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(conn);
        new ServerGamePacketListenerImpl(server, conn, player);
        return player;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) total += s.getCount();
        }
        return total;
    }
}
