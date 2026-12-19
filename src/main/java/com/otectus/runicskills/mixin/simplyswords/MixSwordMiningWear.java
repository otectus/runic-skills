package com.otectus.runicskills.mixin.simplyswords;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.integration.simplyswords.SwordsWear;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The durability a sword spends breaking a block, identified for {@link SwordsWear#spend} (mining).
 *
 * <p>On 1.20.1 {@code SwordItem} overrode {@code mineBlock}; in 1.21.1 a sword carries a
 * {@code minecraft:tool} component and the base {@code Item#mineBlock} spends
 * {@code tool.damagePerBlock()} for every item that has one. The wrapper only claims the spend for a
 * {@code SwordItem}, so every other tool's mining wear is untouched, as before.
 */
@Mixin(Item.class)
public abstract class MixSwordMiningWear {
    @WrapOperation(method = "mineBlock", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void runicskills$miningWear(ItemStack stack, int amount, LivingEntity user, EquipmentSlot slot, Operation<Void> original) {
        if (!(stack.getItem() instanceof SwordItem)) { original.call(stack, amount, user, slot); return; }
        try (var ignored = SwordsWear.spend(stack, user, null, true)) { original.call(stack, amount, user, slot); }
    }
}
