package com.otectus.runicskills.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.context.CommandContext;
import com.otectus.runicskills.config.snapshot.ConfigScope;
import com.otectus.runicskills.config.snapshot.GameplayConfigSnapshot;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.network.packet.client.ConfigSyncCP;
import com.otectus.runicskills.network.packet.client.GameplayConfigCP;
import com.otectus.runicskills.network.packet.client.PerkGroupsSyncCP;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class SkillsReloadCommand {

    public static LiteralCommandNode<CommandSourceStack> register(CommandDispatcher<CommandSourceStack> dispatcher) {
        return dispatcher.register((Commands.literal("skillsreload").requires((source) -> {
            return source.hasPermission(2);
        })).executes(SkillsReloadCommand::execute));
    }

    /**
     * Reloads every config file and reports what that did.
     *
     * <p>The command used to print "Forcing refresh of skills..." and nothing else, which was the
     * whole problem: an operator had no way to tell which of their edits had taken effect, which
     * needed a restart, and which had changed the server's behaviour while connected clients
     * carried on using their own values (RS10-005). It now names the counts and, critically, lists
     * the restart-required settings it read but could not apply.
     */
    private static int execute(CommandContext<CommandSourceStack> command){
        MinecraftServer server = command.getSource().getServer();
        reload(server);

        int liveServer = GameplayConfigSnapshot.countWithScope(ConfigScope.LIVE_SERVER);
        int players = server == null ? 0 : server.getPlayerList().getPlayers().size();
        command.getSource().sendSuccess(() -> Component.literal(
                "Runic Skills: reloaded " + liveServer + " live setting(s); re-synced "
                + players + " player(s)."), true);

        List<String> restartRequired = GameplayConfigSnapshot.restartRequiredChangesSinceStartup();
        if (!restartRequired.isEmpty()) {
            command.getSource().sendFailure(Component.literal(
                    "These setting(s) changed but need a restart to take effect: "
                    + String.join(", ", restartRequired)));
        }

        return Command.SINGLE_SUCCESS;
    }

    /** Shared by the operator command and local-world config editor; call on the server thread. */
    public static void reload(MinecraftServer server) {
        HandlerSkill.ForceRefresh();

        // Re-sync to every connected client. Without this, the lock-items list
        // is only refreshed server-side; clients keep their stale cache (which
        // InteractionEventHandler also consults, since events fire on both sides)
        // until they relog.
        if (server != null) {
            ConfigSyncCP.sendToAllPlayers();
            int configuredSwapTicks = com.otectus.runicskills.common.util.PerkSwapCooldownMath.clampConfiguredTicks(
                    com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().perkSwapCooldownTicks);
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                com.otectus.runicskills.network.ServerNetworking.sendToPlayer(new com.otectus.runicskills.network.packet.client.IntegrationStatusCP(), sp);
                PerkGroupsSyncCP.sendToPlayer(sp);
                clampSwapCooldown(sp, configuredSwapTicks);
                com.otectus.runicskills.network.packet.client.FeatureAvailabilityCP.sendToPlayer(sp);
                // Suspends what the new settings switched off, restores what they switched on, and
                // reapplies passive attributes, all without a relog.
                com.otectus.runicskills.registry.availability.FeatureReconciler.refresh(sp);
                com.otectus.runicskills.common.inventory.InventoryReconciliation.restore(sp);
                if (com.otectus.runicskills.common.inventory.StackRepresentationProvider.decision().grantsPackMuleCapacity()) {
                    com.otectus.runicskills.common.inventory.InventoryReconciliation.normalize(sp, false);
                }
                sp.containerMenu.broadcastFullState();
            }
        }

    }

    /**
     * Clamps {@code player}'s active {@code COOLDOWN_PERK_SWAP} to {@code configuredSwapTicks}
     * (clearing it when reloaded to {@code 0}) and re-syncs capability state when changed.
     */
    public static boolean clampSwapCooldown(ServerPlayer player, int configuredSwapTicks) {
        com.otectus.runicskills.common.capability.SkillCapability cap =
                com.otectus.runicskills.common.capability.SkillCapability.get(player);
        if (cap == null) return false;
        int rawSwap = cap.getCooldown(com.otectus.runicskills.common.capability.SkillCapability.COOLDOWN_PERK_SWAP);
        int clampedSwap = com.otectus.runicskills.common.util.PerkSwapCooldownMath.effectiveRemainingTicks(
                rawSwap, configuredSwapTicks);
        if (clampedSwap == rawSwap) return false;
        cap.setCooldown(com.otectus.runicskills.common.capability.SkillCapability.COOLDOWN_PERK_SWAP, clampedSwap);
        com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP.send(player);
        return true;
    }
}
