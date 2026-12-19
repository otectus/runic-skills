package com.otectus.runicskills.mixin.parcool;

import com.alrex.parcool.api.action.ActionEntry;
import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks ParCool's server-side XP-based {@code ActionCapabilities.unlock} when ParCool's Skill Tree
 * is disabled in favor of Runic Skills.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.action.ActionCapabilities", remap = false)
public abstract class MixParCoolActionCapabilities {

    @Inject(
            method = "unlock(Lnet/minecraft/server/level/ServerPlayer;Lcom/alrex/parcool/api/action/ActionEntry;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0,
            expect = 1
    )
    private void runicskills$blockNativeXpUnlock(ServerPlayer player, ActionEntry<?> action, CallbackInfo ci) {
        if (ParCoolActionBridge.isSkillTreeDisabled()) {
            ci.cancel();
        }
    }
}
