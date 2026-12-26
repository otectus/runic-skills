package com.otectus.runicskills.mixin.parcool;

import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enforces {@code parcool_dodge} on the server before ParCool 3.4.3.3-NF's
 * {@code PlayerDamageHandler.onAttack} can grant Dodge invulnerability frames.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.handlers.PlayerDamageHandler", remap = false)
public class MixParCoolV3PlayerDamageHandler {

    @Inject(
            method = "onAttack(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private static void runicskills$gateServerDodgeIFrames(LivingIncomingDamageEvent event, CallbackInfo ci) {
        if (event.getEntity() instanceof Player player
                && !player.level().isClientSide()
                && !ParCoolV3ActionBridge.canUsePerkAction(player, "parcool_dodge")) {
            ci.cancel();
        }
    }
}
