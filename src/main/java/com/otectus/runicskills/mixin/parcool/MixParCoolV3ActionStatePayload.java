package com.otectus.runicskills.mixin.parcool;

import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Server-authoritative admission filter on ParCool 3.4.3.3-NF's {@code ActionStatePayload}:
 * strips unauthorized {@code Start}/{@code Normal} entries before server state mutation and before
 * {@code ActionSynchronizationBroadcaster.onTick} broadcasts the queued payload to other clients,
 * while always preserving {@code Finish} transitions.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.network.payload.ActionStatePayload", remap = false)
public class MixParCoolV3ActionStatePayload {

    @Shadow(remap = false)
    @Final
    @Mutable
    private List<Object> states;

    @Inject(
            method = "processPlayer(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private void runicskills$filterServerActionStates(Player player, CallbackInfo ci) {
        if (player == null || player.level().isClientSide()) return;
        List<Object> filtered = ParCoolV3ActionBridge.filterNeoForgeServerStates(player, this.states);
        this.states = filtered;
        if (filtered.isEmpty()) {
            ci.cancel();
        }
    }
}
