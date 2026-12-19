package com.otectus.runicskills.gametest;

import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.network.ConfigurationTask;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * A server-bound payload context for a GameTest player, so a test can call a payload's
 * {@code handle(IPayloadContext)} exactly as NeoForge would after decoding it.
 *
 * <p>NeoForge runs payload handlers on the main thread, which a GameTest already is, so queued work
 * runs immediately; the listener is the player's own packet listener, so a reply goes where a real one
 * would. The Forge line built a {@code NetworkEvent.Context} by reflection for the same purpose.
 */
public final class TestPayloadContexts {
    private TestPayloadContexts() {}

    public static IPayloadContext serverbound(ServerPlayer player) {
        return new IPayloadContext() {
            @Override public ICommonPacketListener listener() { return player.connection; }
            @Override public Player player() { return player; }
            @Override public CompletableFuture<Void> enqueueWork(Runnable task) {
                task.run();
                return CompletableFuture.completedFuture(null);
            }
            @Override public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) {
                return CompletableFuture.completedFuture(task.get());
            }
            @Override public PacketFlow flow() { return PacketFlow.SERVERBOUND; }
            @Override public void handle(CustomPacketPayload payload) {
                throw new UnsupportedOperationException("nested payload handling is not part of these tests");
            }
            @Override public void finishCurrentTask(ConfigurationTask.Type type) {
                throw new UnsupportedOperationException("configuration tasks are not part of these tests");
            }
        };
    }
}
