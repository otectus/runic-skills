package com.otectus.runicskills.mixin.simplyswords;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.otectus.runicskills.integration.simplyswords.SwordsWear;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import java.util.function.Consumer;

/**
 * The durability a sword spends on an ordinary melee hit, identified for {@link SwordsWear#spend}.
 *
 * <p>1.21.1 spends it in {@code SwordItem#postHurtEnemy} ({@code hurtAndBreak(1, attacker, MAINHAND)});
 * 1.20.1 spent it in {@code hurtEnemy} with a break consumer. Mining wear no longer lives on
 * {@code SwordItem} at all — a sword's {@code minecraft:tool} component is spent by the base
 * {@code Item#mineBlock} — so that half is {@link MixSwordMiningWear}.
 */
@Mixin(SwordItem.class)
public abstract class MixSwordOrdinaryWear {
    @WrapOperation(method = "postHurtEnemy", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void runicskills$meleeWear(ItemStack stack, int amount, LivingEntity user, net.minecraft.world.entity.EquipmentSlot slot,
            Operation<Void> original, @Local(argsOnly = true, ordinal = 0) LivingEntity target) {
        try (var ignored = SwordsWear.spend(stack, user, target, false)) { original.call(stack, amount, user, slot); }
    }
}
