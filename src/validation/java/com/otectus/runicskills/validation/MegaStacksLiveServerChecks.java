package com.otectus.runicskills.validation;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Opt-in dedicated/integrated server probe for live Mega Stacks / Runic Pack Mule verification.
 * Never included in distributable JARs; compiled only into {@code productionValidationJar}.
 */
@Mod.EventBusSubscriber(modid = "runicskills_validation")
public final class MegaStacksLiveServerChecks {
    private MegaStacksLiveServerChecks() {}

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (!Boolean.getBoolean("runicskills.megastacksLive")) return;
        RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_SERVER registered /megastacks_probe");
        event.getDispatcher().register(Commands.literal("megastacks_probe")
                .then(Commands.literal("setup")
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .executes(ctx -> setup(ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "mode"), ctx.getSource()))))
                .then(Commands.literal("survival")
                        .executes(ctx -> survival(ctx.getSource().getPlayerOrException(), ctx.getSource())))
                .then(Commands.literal("verify")
                        .then(Commands.argument("tag", StringArgumentType.word())
                                .then(Commands.argument("slot0", IntegerArgumentType.integer(0))
                                        .then(Commands.argument("slot1", IntegerArgumentType.integer(0))
                                                .executes(ctx -> verify(
                                                        ctx.getSource().getPlayerOrException(),
                                                        StringArgumentType.getString(ctx, "tag"),
                                                        IntegerArgumentType.getInteger(ctx, "slot0"),
                                                        IntegerArgumentType.getInteger(ctx, "slot1"),
                                                        ctx.getSource())))))));
    }

    private static int setup(ServerPlayer player, String mode, net.minecraft.commands.CommandSourceStack source) {
        player.setGameMode(GameType.CREATIVE);
        player.getInventory().clearContent();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        if ("runic".equals(mode)) {
            var cap = SkillCapability.get(player);
            int targetLevel = Math.max(32, HandlerCommonConfig.HANDLER.instance().packMuleRank3RequiredLevel);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), targetLevel);
            cap.setPerkRank(RegistryPerks.PACK_MULE.get(), 3);
            SyncSkillCapabilityCP.send(player);
        }
        player.containerMenu.broadcastFullState();
        int capacity = PlayerStackPolicy.capacity(player, new ItemStack(Items.STONE));
        RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_SERVER setup mode={} provider={} stoneCapacity={} player={}",
                mode, StackRepresentationProvider.selected(), capacity, player.getGameProfile().getName());
        source.sendSuccess(() -> Component.literal("MEGASTACKS_PROBE_READY:" + mode), false);
        return 1;
    }

    private static int survival(ServerPlayer player, net.minecraft.commands.CommandSourceStack source) {
        player.setGameMode(GameType.SURVIVAL);
        player.containerMenu.broadcastFullState();
        RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_SERVER survival player={}", player.getGameProfile().getName());
        source.sendSuccess(() -> Component.literal("MEGASTACKS_PROBE_SURVIVAL"), false);
        return 1;
    }

    private static int verify(ServerPlayer player, String tag, int expected0, int expected1,
            net.minecraft.commands.CommandSourceStack source) {
        ItemStack s0 = player.getInventory().getItem(0);
        ItemStack s1 = player.getInventory().getItem(1);
        ItemStack carried = player.containerMenu.getCarried();
        int c0 = s0.getCount();
        int c1 = s1.getCount();
        boolean itemsOk = (expected0 == 0 ? s0.isEmpty() : s0.is(Items.STONE))
                && (expected1 == 0 ? s1.isEmpty() : s1.is(Items.STONE));
        boolean cleanTags = !hasOverflowTag(s0) && !hasOverflowTag(s1);
        if (c0 != expected0 || c1 != expected1 || !carried.isEmpty() || !itemsOk || !cleanTags) {
            RunicSkills.getLOGGER().error(
                    "MEGASTACKS_LIVE_SERVER FAIL {} provider={} expected=({}, {}) actual=({}, {}) items=({}, {}) carried={} cleanTags={}",
                    tag, StackRepresentationProvider.selected(), expected0, expected1, c0, c1,
                    s0.getItem(), s1.getItem(), carried, cleanTags);
            source.sendFailure(Component.literal("MEGASTACKS_PROBE_FAIL:" + tag));
            return 0;
        }
        RunicSkills.getLOGGER().info("MEGASTACKS_LIVE_SERVER PASS {} provider={} slot0={} slot1={}",
                tag, StackRepresentationProvider.selected(), c0, c1);
        source.sendSuccess(() -> Component.literal("MEGASTACKS_PROBE_OK:" + tag), false);
        return 1;
    }

    private static boolean hasOverflowTag(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("megastacks:count");
    }
}
