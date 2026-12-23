package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Native algorithms retain their callbacks and payments. Every wrapper invokes the original call
 * first and only widens eligible boosted player destinations.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class MixPackMuleMenu {
    /** These reads bound the cursor/clone; drag insertion additionally takes the destination minimum. */
    @WrapOperation(method = "doClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int runicskills$cursorCapacity(ItemStack stack, Operation<Integer> original,
            int slotId, int button, ClickType click, Player player) {
        int base = original.call(stack);
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity() || base != 64) return base;
        int boosted = PlayerStackPolicy.capacity(player, stack);
        return boosted > base ? boosted : base;
    }

    @WrapOperation(method = "canItemQuickReplace", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int runicskills$dragDestination(ItemStack stack, Operation<Integer> original,
            Slot slot, ItemStack source, boolean sizeMatters) {
        int base = original.call(stack);
        if (slot == null || !StackRepresentationProvider.decision().grantsPackMuleCapacity() || base != 64) return base;
        int boosted = slot.getMaxStackSize(stack);
        return boosted > base ? boosted : base;
    }
}
