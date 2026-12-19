package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.otectus.runicskills.common.combat.DamageStages;
import com.otectus.runicskills.integration.common.RunicGuard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@link MixDamageStages} for {@code Player}, which reimplements {@code actuallyHurt} without calling
 * the {@code LivingEntity} version (food exhaustion and damage statistics live in its copy). Forge
 * called both of its hooks from both copies too, and the Forge line's Guard mixin targeted both. The
 * damage-container stack is declared on {@code LivingEntity}, which a {@code Player} mixin cannot
 * shadow, so it is read through {@link MixLivingEntityAccess}.
 */
@Mixin(Player.class)
public abstract class MixPlayerDamageStages {

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true, require = 1)
    private void runicskills$hurtStage(DamageSource source, float amount, CallbackInfo ci,
                                       @Share("guardIncoming") LocalRef<RunicGuard.Incoming> incoming,
                                       @Share("healthBefore") LocalFloatRef health) {
        Player self = (Player) (Object) this;
        incoming.set(RunicGuard.incoming(self));
        health.set(self.getHealth());
        if (DamageStages.hurt(self, source, ((MixLivingEntityAccess) self).runicskills$damageContainers())) {
            DamageStages.landed(self, source, 0.0F);
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "actuallyHurt", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/damagesource/DamageContainer;getNewDamage()F", ordinal = 3))
    private float runicskills$damageStage(float healthLoss, @Local(argsOnly = true) DamageSource source,
                                          @Share("guardIncoming") LocalRef<RunicGuard.Incoming> incoming) {
        Player self = (Player) (Object) this;
        return DamageStages.damage(self, source, ((MixLivingEntityAccess) self).runicskills$damageContainers(),
                healthLoss, incoming.get());
    }

    @Inject(method = "actuallyHurt", at = @At("RETURN"), require = 1)
    private void runicskills$landed(DamageSource source, float amount, CallbackInfo ci,
                                    @Share("healthBefore") LocalFloatRef health) {
        Player self = (Player) (Object) this;
        DamageStages.landed(self, source, health.get() - self.getHealth());
    }
}
