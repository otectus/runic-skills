package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.effects.EffectApplicationContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SuspiciousStewItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import java.util.function.Consumer;

/** Stew reads effects from NBT instead of FoodProperties. Scope each actual native application. */
@Mixin(SuspiciousStewItem.class)
public abstract class MixSuspiciousStewItem {
    /**
     * 1.21 reads the stew's {@code suspicious_stew_effects} component and calls {@code addEffect} for
     * each entry directly in {@code finishUsingItem} (1.20.1 went through {@code listPotionEffects} with
     * a consumer), so the native call is wrapped here, each effect inside its own FOOD context.
     */
    @WrapOperation(method = "finishUsingItem", require = 1, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean runicskills$stewEffects(LivingEntity eater, MobEffectInstance effect, Operation<Boolean> original) {
        return EffectApplicationContext.apply(eater, effect, EffectApplicationContext.Origin.FOOD,
                () -> original.call(eater, effect));
    }
}
