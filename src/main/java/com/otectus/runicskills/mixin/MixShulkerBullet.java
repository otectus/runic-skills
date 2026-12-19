package com.otectus.runicskills.mixin;

import com.otectus.runicskills.registry.RegistryPerks;
import com.google.common.base.MoreObjects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Turtle Shield: a shulker bullet's Levitation does not take hold of a player with the perk.
 *
 * <p>The Forge line replaced the whole {@code onHitEntity} body with a copy that skipped the effect.
 * 1.21 changed that body (post-attack enchantment effects now run through
 * {@code EnchantmentHelper.doPostAttackEffects}), so a copy would drift from vanilla; this wraps only
 * the Levitation call and leaves every other line, and every other mod's change to it, as it is.
 */
@Mixin(ShulkerBullet.class)
public abstract class MixShulkerBullet {
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onHitEntity", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean runicskills$turtleShield(LivingEntity target, MobEffectInstance effect, Entity source,
                                             com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
        if (target instanceof Player player && RegistryPerks.TURTLE_SHIELD != null
                && RegistryPerks.TURTLE_SHIELD.get().isEnabled(player)) {
            return false;
        }
        return original.call(target, effect, source);
    }
}
