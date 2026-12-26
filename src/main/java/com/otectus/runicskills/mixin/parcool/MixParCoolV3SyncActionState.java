package com.otectus.runicskills.mixin.parcool;

import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

/**
 * Server-authoritative admission filter on ParCool 3.4.3.3's {@code SyncActionStateMessage}:
 * strips unauthorized {@code Start}/{@code Normal} action state transitions before server state
 * mutation (e.g. {@code FastRun} speed attribute, {@code Dodge} active state) or broadcast to
 * other players, while always allowing {@code Finish} transitions through.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.network.SyncActionStateMessage", remap = false)
public class MixParCoolV3SyncActionState {

    @Shadow(remap = false)
    private byte[] buffer;

    @Inject(
            method = "lambda$handleServer$0(Ljava/util/function/Supplier;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void runicskills$filterServerActionStates(Supplier<NetworkEvent.Context> contextSupplier, CallbackInfo ci) {
        ServerPlayer sender = contextSupplier.get().getSender();
        if (sender == null) {
            ci.cancel();
            return;
        }
        byte[] filtered = ParCoolV3ActionBridge.filterForgeServerSyncBuffer(sender, this.buffer);
        if (filtered == null || filtered.length == 0) {
            ci.cancel();
            return;
        }
        this.buffer = filtered;
    }
}
