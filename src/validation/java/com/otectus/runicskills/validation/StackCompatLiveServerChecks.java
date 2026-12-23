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
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.items.wrapper.PlayerInvWrapper;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Opt-in dedicated/integrated server probe for Runic Skills 2.4.9 stack-representation,
 * provider-transition persistence, and currency compatibility validation on NeoForge 1.21.1.
 * Compiled ONLY into {@code productionValidationJar}; never shipped in release JARs.
 * Activated strictly via {@code -Drunicskills.stackCompatLive=true}.
 */
@EventBusSubscriber(modid = "runicskills_validation")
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
        report.put("readsLegacyRunicSaves", decision.readsLegacyRunicSaves());
        report.put("ownsCreativeDecode", decision.ownsCreativeDecode());
        report.put("ownsCreativePlacement", decision.ownsCreativePlacement());
        report.put("boundKnown", decision.boundKnown());
        report.put("maxRepresentableCount", decision.boundKnown() ? decision.maxRepresentableCount() : "unknown");
        report.put("wireSignature", decision.wireSignature());
        report.put("safeDecodePath", decision.safeDecodePath());
        report.put("resolutionFailed", decision.resolutionFailed());
        report.put("detail", decision.detail());
        Map<String, String> hooks = new LinkedHashMap<>();
        for (String name : new String[]{"MixCreativeSlotCodec", "MixPackMulePacketListener",
                "MixPackMuleMenu", "MixInvWrapper"}) {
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

            // Wire VarInt & Creative codec check
            int testWireCount = decision.grantsPackMuleCapacity() ? 256 : Math.min(99, decision.boundKnown() ? decision.maxRepresentableCount() : 64);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            try {
                ItemStack wired = new ItemStack(Items.COBBLESTONE, testWireCount);
                wired.set(DataComponents.CUSTOM_NAME, Component.literal("WireProbe"));
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, wired);
                buf.writeUtf("tail_ok");
                ItemStack decoded = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                String tail = buf.readUtf();
                checks.put("wireTestCount", testWireCount);
                checks.put("wireDecodedCount", decoded.getCount());
                checks.put("wireTailOk", "tail_ok".equals(tail) && buf.readableBytes() == 0);
                if (decoded.getCount() != testWireCount || !"tail_ok".equals(tail) || buf.readableBytes() != 0) {
                    failures.add("Wire round-trip mismatch: expected=" + testWireCount + " got=" + decoded.getCount());
                }
            } finally {
                buf.release();
            }
            if (decision.ownsCreativeDecode()) {
                var cbuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
                try {
                    var pkt = new ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.STONE, 256));
                    ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(cbuf, pkt);
                    var decoded = ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(cbuf);
                    checks.put("creativeDecode256", decoded.itemStack().getCount());
                    if (decoded.itemStack().getCount() != 256) {
                        failures.add("Creative decode 256 failed: " + decoded.itemStack().getCount());
                    }
                } finally {
                    cbuf.release();
                }
            }

            // Numismatic Overhaul currency, InvWrapper pass-through & Haggler multi-customer check
            Item bronze = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "bronze_coin"));
            Item silver = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "silver_coin"));
            Item gold = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "gold_coin"));
            Item bag = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "money_bag"));
            if (bronze != Items.AIR && silver != Items.AIR) {
                Map<String, Object> numis = new LinkedHashMap<>();
                ItemStack bronzeStack = new ItemStack(bronze, 1);
                ItemStack silverStack = new ItemStack(silver, 1);
                ItemStack goldStack = gold != Items.AIR ? new ItemStack(gold, 1) : ItemStack.EMPTY;
                ItemStack bagStack = bag != Items.AIR ? new ItemStack(bag, 1) : ItemStack.EMPTY;
                numis.put("bronzeMax", bronzeStack.getMaxStackSize());
                numis.put("bronzeCap", PlayerStackPolicy.capacity(haggler, bronzeStack));
                numis.put("bronzeEligible", PlayerStackPolicy.eligible(bronzeStack));
                numis.put("silverEligible", PlayerStackPolicy.eligible(silverStack));
                numis.put("goldEligible", !goldStack.isEmpty() && PlayerStackPolicy.eligible(goldStack));
                numis.put("bagEligible", !bagStack.isEmpty() && PlayerStackPolicy.eligible(bagStack));
                if (PlayerStackPolicy.eligible(bronzeStack) || PlayerStackPolicy.eligible(silverStack)
                        || (!goldStack.isEmpty() && PlayerStackPolicy.eligible(goldStack))
                        || (!bagStack.isEmpty() && PlayerStackPolicy.eligible(bagStack))) {
                    failures.add("Numismatic currency item marked Pack Mule eligible");
                }
                // Exercise PlayerInvWrapper insertItem with coins (must not inflate or break Numismatic 4.0.0 InvWrapperMixin)
                PlayerInvWrapper wrapper = new PlayerInvWrapper(haggler.getInventory());
                ItemStack rem = wrapper.insertItem(5, new ItemStack(bronze, 50), false);
                numis.put("wrapperCoinRemainder", rem.getCount());
                if (!rem.isEmpty()) failures.add("PlayerInvWrapper failed to accept 50 bronze coins");

                Villager v = EntityType.VILLAGER.create(server.overworld());
                if (v != null) {
                    MerchantOffer oneSilver = new MerchantOffer(new ItemCost(silver, 1), Optional.empty(),
                            new ItemStack(Items.DIAMOND, 1), 10, 1, 0.05F);
                    boolean hasReputationMixin = VillagerTradePricing.hasNumismaticTradeOfferBridge();
                    MerchantOffer testOffer = hasReputationMixin
                            ? oneSilver
                            : new MerchantOffer(new ItemCost(silver, 10), Optional.empty(),
                                    new ItemStack(Items.DIAMOND, 1), 10, 1, 0.05F);
                    v.getOffers().clear();
                    v.getOffers().add(testOffer);
                    if (!hasReputationMixin) v.getOffers().add(oneSilver);
                    long before = VillagerTradePricing.readCurrencyStackValue(testOffer.getCostA());
                    Method update = Villager.class.getDeclaredMethod("updateSpecialPrices", Player.class);
                    update.setAccessible(true);
                    Method reset = Villager.class.getDeclaredMethod("resetSpecialPrices");
                    reset.setAccessible(true);
                    update.invoke(v, haggler);
                    long afterHaggler = VillagerTradePricing.readCurrencyStackValue(testOffer.getCostA());
                    int oneSilverAfter = oneSilver.getCostA().getCount();
                    reset.invoke(v);
                    ServerPlayer plain = makePlayer(server, UUID.fromString("22222222-3333-4444-5555-666666666666"), "PlainCustomer");
                    update.invoke(v, plain);
                    long afterSecondCustomer = VillagerTradePricing.readCurrencyStackValue(testOffer.getCostA());
                    numis.put("hasReputationMixin", hasReputationMixin);
                    numis.put("tradeBefore", before);
                    numis.put("tradeAfterHaggler", afterHaggler);
                    numis.put("tradeAfterSecondCustomer", afterSecondCustomer);
                    if (!hasReputationMixin) {
                        numis.put("oneSilverCountAfterHaggler", oneSilverAfter);
                        if (oneSilverAfter != 1) {
                            failures.add("Stack-count fork unexpectedly altered 1-coin offer: " + oneSilverAfter);
                        }
                    }
                    if (before > 0 && afterHaggler >= before) {
                        failures.add("Haggler did not discount Numismatic offer: before=" + before + " after=" + afterHaggler);
                    }
                    if (before > 0 && afterSecondCustomer != before) {
                        failures.add("Second customer leaked Haggler discount: before=" + before + " second=" + afterSecondCustomer);
                    }
                }
                checks.put("numismatic", numis);
            }

            // Upstack negative-control check (when installed)
            if (ModList.get().isLoaded("upstack")) {
                Map<String, Object> up = new LinkedHashMap<>();
                ItemStack saddle = new ItemStack(Items.SADDLE);
                ItemStack egg = new ItemStack(Items.EGG);
                ItemStack stone = new ItemStack(Items.STONE);
                up.put("saddleMax", saddle.getMaxStackSize());
                up.put("saddleCap", PlayerStackPolicy.capacity(haggler, saddle));
                up.put("eggMax", egg.getMaxStackSize());
                up.put("eggCap", PlayerStackPolicy.capacity(haggler, egg));
                up.put("stoneCap", PlayerStackPolicy.capacity(haggler, stone));
                if (PlayerStackPolicy.capacity(haggler, stone) != 256) {
                    failures.add("Upstack blocked ordinary stone Pack Mule cap: " + PlayerStackPolicy.capacity(haggler, stone));
                }
                if (PlayerStackPolicy.capacity(haggler, saddle) > saddle.getMaxStackSize()) {
                    failures.add("Pack Mule multiplied Upstack saddle: max=" + saddle.getMaxStackSize()
                            + " cap=" + PlayerStackPolicy.capacity(haggler, saddle));
                }
                if (PlayerStackPolicy.capacity(haggler, egg) > egg.getMaxStackSize()) {
                    failures.add("Pack Mule multiplied Upstack egg: max=" + egg.getMaxStackSize()
                            + " cap=" + PlayerStackPolicy.capacity(haggler, egg));
                }
                checks.put("upstack", up);
            }

            // Provider-transition real-disk save/load test
            String phase = System.getProperty("runicskills.stackCompatTransition", "");
            if (!phase.isEmpty()) {
                Path datPath = server.getServerDirectory().resolve("transition-player.dat");
                Map<String, Object> trans = new LinkedHashMap<>();
                trans.put("phase", phase);
                if ("write".equals(phase)) {
                    ItemStack cobble = new ItemStack(Items.COBBLESTONE, 256);
                    cobble.set(DataComponents.CUSTOM_NAME, Component.literal("Named 256 Cargo"));
                    ItemStack planks = new ItemStack(Items.OAK_PLANKS, 192);
                    haggler.getInventory().setItem(0, cobble);
                    haggler.getInventory().setItem(1, planks);
                    CompoundTag saved = haggler.saveWithoutId(new CompoundTag());
                    NbtIo.writeCompressed(saved, datPath);
                    trans.put("wroteCobble", 256);
                    trans.put("wrotePlanks", 192);
                } else if ("load_and_save".equals(phase) || "verify_rollback".equals(phase)) {
                    CompoundTag loadedTag = NbtIo.readCompressed(datPath, NbtAccounter.unlimitedHeap());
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
                    String slot0Name = loaded.getInventory().getItem(0).getHoverName().getString();
                    trans.put("invCobble", invCobble);
                    trans.put("invPlanks", invPlanks);
                    trans.put("slot0Name", slot0Name);
                    trans.put("pendingRecoveryEntries", pending);
                    trans.put("unresolvedEntries", unresolved);
                    trans.put("learnedRank", learned);
                    trans.put("effectiveRank", effective);
                    if (learned != 3) failures.add("Transition lost learned Pack Mule rank: " + learned);
                    if (invCobble != 256) {
                        failures.add("NeoForge transition/rollback cobble mismatch (expected 256, not 99!): inv="
                                + invCobble + " pending=" + pending + " unresolved=" + unresolved);
                    }
                    if (invPlanks != 192) {
                        failures.add("NeoForge transition/rollback planks mismatch (expected 192!): inv="
                                + invPlanks + " pending=" + pending + " unresolved=" + unresolved);
                    }
                    CompoundTag reSaved = loaded.saveWithoutId(new CompoundTag());
                    NbtIo.writeCompressed(reSaved, datPath);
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
            Path out = server.getServerDirectory().resolve("stack-compat-report.json");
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
        GameProfile profile = new GameProfile(id, name);
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        Connection conn = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(conn);
        new ServerGamePacketListenerImpl(server, conn, player, CommonListenerCookie.createInitial(profile, false));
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
