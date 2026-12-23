package com.otectus.runicskills.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Deliberate, lossless preparation and recovery management for Pack Mule stacks. */
public final class PackMuleCommand {
    private PackMuleCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("packmule")
                .then(Commands.literal("status")
                        .executes(c -> status(c.getSource(), c.getSource().getPlayerOrException(), false))
                        .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                                .executes(c -> status(c.getSource(), EntityArgument.getPlayer(c, "player"), false))))
                .then(Commands.literal("normalize")
                        .executes(c -> status(c.getSource(), c.getSource().getPlayerOrException(), true))
                        .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                                .executes(c -> status(c.getSource(), EntityArgument.getPlayer(c, "player"), true))))
                .then(Commands.literal("retry")
                        .executes(c -> retry(c.getSource(), c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                                .executes(c -> retry(c.getSource(), EntityArgument.getPlayer(c, "player")))));
    }

    private static int status(CommandSourceStack source, ServerPlayer player, boolean normalize) {
        var decision = StackRepresentationProvider.decision();
        boolean deferred = !decision.grantsPackMuleCapacity();
        if (normalize) {
            InventoryReconciliation.restore(player, true);
            InventoryReconciliation.normalize(player, true);
            player.containerMenu.broadcastFullState();
            player.getInventory().setChanged();
            if (deferred) {
                source.sendSuccess(() -> Component.translatable("message.runicskills.pack_mule.normalize_foreign",
                        decision.primaryOwnerLabel()), false);
            }
        }
        int effectiveRank = PlayerStackPolicy.rank(player);
        int learnedRank = PlayerStackPolicy.learnedRank(player);
        int overLimit = InventoryReconciliation.overNativeSlotCount(player);
        int pending = InventoryReconciliation.pendingRecoveryCount(player);
        int unresolved = InventoryReconciliation.unresolvedCount(player);
        int remaining = overLimit + pending + unresolved;

        source.sendSuccess(() -> Component.translatable("message.runicskills.pack_mule.status", effectiveRank, remaining), false);
        if (deferred) {
            source.sendSuccess(() -> Component.translatable("message.runicskills.pack_mule.status_deferred",
                    decision.primaryOwnerLabel(), learnedRank, effectiveRank), false);
        }
        if (pending > 0 || unresolved > 0) {
            source.sendSuccess(() -> Component.translatable("message.runicskills.pack_mule.status_recovery",
                    overLimit, pending, unresolved), false);
        }
        if (remaining > 0) {
            source.sendFailure(Component.translatable("message.runicskills.pack_mule.make_room"));
        }
        return remaining == 0 ? 1 : 0;
    }

    private static int retry(CommandSourceStack source, ServerPlayer player) {
        boolean nativeLimits = !StackRepresentationProvider.decision().grantsPackMuleCapacity();
        InventoryReconciliation.RetryResult result = InventoryReconciliation.retryUnresolved(player, nativeLimits);
        player.containerMenu.broadcastFullState();
        player.getInventory().setChanged();
        source.sendSuccess(() -> Component.translatable("message.runicskills.pack_mule.retry_result",
                result.resolved(), result.queuedForSpace(), result.remainingUnresolved()), false);
        return result.remainingUnresolved() == 0 ? 1 : 0;
    }
}
