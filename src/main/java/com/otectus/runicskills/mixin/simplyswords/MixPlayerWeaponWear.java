package com.otectus.runicskills.mixin.simplyswords;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.integration.simplyswords.SwordsWear;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Marks the durability a melee hit costs as that hit's own (the "direct" half of {@link SwordsWear}).
 *
 * <p>1.21 split the old {@code ItemStack#hurtEnemy(LivingEntity, Player)} into {@code hurtEnemy}
 * (effects, returns whether the item counts the hit) and {@code postHurtEnemy}, which is where a sword
 * spends its point of durability ({@code SwordItem#postHurtEnemy}). The scope therefore wraps
 * {@code postHurtEnemy}'s single call in {@code Player#attack}, so the wear it causes is attributed to
 * exactly this hit, as the 1.20.1 hook attributed the wear inside {@code hurtEnemy}.
 */
@Mixin(Player.class)
public abstract class MixPlayerWeaponWear {
    @WrapOperation(method = "attack", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;postHurtEnemy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/player/Player;)V"))
    private void runicskills$directWeaponWear(ItemStack stack, LivingEntity target, Player actor, Operation<Void> original) {
        try (var ignored = SwordsWear.direct(stack, target, actor)) { original.call(stack, target, actor); }
    }
}
