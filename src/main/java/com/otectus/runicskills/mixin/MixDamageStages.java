package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.otectus.runicskills.common.combat.DamageStages;
import com.otectus.runicskills.integration.common.RunicGuard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Stack;

/**
 * The two Forge damage stages NeoForge 1.21.1 has no event for, in {@code LivingEntity#actuallyHurt},
 * together with what the Forge line's {@code MixGuardDamage} did at the same points. See
 * {@link com.otectus.runicskills.common.combat.RunicHurtEvent},
 * {@link com.otectus.runicskills.common.combat.RunicDamageEvent} and {@link DamageStages}.
 *
 * <p>Order, as on Forge: the Guard snapshot and the health before the hit are taken first; then the
 * hurt stage; then, after armour and absorption, the damage stage, the primary-hit accounting and
 * Guard; finally, at return, the committed health loss is recorded. Forge's early {@code return} for
 * a cancelled hurt event reached the {@code RETURN} injector, so a hit that ends at the hurt stage is
 * recorded (as zero) before this cancels.
 *
 * <p>The health-stage selector is the fourth {@code DamageContainer#getNewDamage()} call in the
 * method: two in the armour reduction, one in the magic reduction, then the read of the health loss
 * after absorption ({@code float f1 = this.damageContainers.peek().getNewDamage()} in NeoForge
 * 21.1.265's patched source). {@code require = 1} turns a changed method into a startup failure
 * rather than a silently missing stage.
 */
@Mixin(LivingEntity.class)
public abstract class MixDamageStages {
    @Shadow
    protected Stack<DamageContainer> damageContainers;

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true, require = 1)
    private void runicskills$hurtStage(DamageSource source, float amount, CallbackInfo ci,
                                       @Share("guardIncoming") LocalRef<RunicGuard.Incoming> incoming,
                                       @Share("healthBefore") LocalFloatRef health) {
        LivingEntity self = (LivingEntity) (Object) this;
        incoming.set(RunicGuard.incoming(self));
        health.set(self.getHealth());
        if (DamageStages.hurt(self, source, this.damageContainers)) {
            DamageStages.landed(self, source, 0.0F);
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "actuallyHurt", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/damagesource/DamageContainer;getNewDamage()F", ordinal = 3))
    private float runicskills$damageStage(float healthLoss, @Local(argsOnly = true) DamageSource source,
                                          @Share("guardIncoming") LocalRef<RunicGuard.Incoming> incoming) {
        return DamageStages.damage((LivingEntity) (Object) this, source, this.damageContainers, healthLoss, incoming.get());
    }

    @Inject(method = "actuallyHurt", at = @At("RETURN"), require = 1)
    private void runicskills$landed(DamageSource source, float amount, CallbackInfo ci,
                                    @Share("healthBefore") LocalFloatRef health) {
        LivingEntity self = (LivingEntity) (Object) this;
        DamageStages.landed(self, source, health.get() - self.getHealth());
    }
}
