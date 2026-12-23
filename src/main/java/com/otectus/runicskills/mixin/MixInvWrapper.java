package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Narrowed player-inventory {@link InvWrapper} support for Pack Mule.
 *
 * <p>Unboosted transfers (rank 0, deferred Pack Mule, Numismatic coins/bags, containers, and
 * non-player containers) pass straight through without cancelling so NeoForge Numismatic Overhaul:
 * Neoforged 4.0.0's {@code InvWrapperMixin} and vanilla handlers execute natively.
 */
@Mixin(value = InvWrapper.class, remap = false)
public abstract class MixInvWrapper {
    @Shadow public abstract Container getInv();
    @Shadow public abstract int getSlotLimit(int slot);
    @Shadow public abstract boolean isItemValid(int slot, ItemStack stack);

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void runicskills$insert(int index, ItemStack source, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return;
        if (!(getInv() instanceof Inventory inventory) || index < 0 || index >= inventory.getContainerSize()
                || !PlayerStackPolicy.playerSlot(inventory, index) || source.isEmpty()) return;
        int natural = source.getMaxStackSize();
        int capacity = PlayerStackPolicy.capacity(inventory, index, source);
        ItemStack destination = inventory.getItem(index);
        if (capacity <= natural && destination.getCount() <= natural && source.getCount() <= natural) return;

        int slotLimit = getSlotLimit(index);
        int effectiveCapacity = slotLimit < 64 ? Math.min(capacity, slotLimit) : capacity;
        if (!isItemValid(index, source) || !inventory.canPlaceItem(index, source)
                || (!destination.isEmpty() && !ItemStack.isSameItemSameComponents(source, destination))) {
            cir.setReturnValue(source);
            return;
        }
        int amount = StackCapacityMath.insertable(source.getCount(), destination.getCount(), effectiveCapacity);
        if (amount == 0) {
            cir.setReturnValue(source);
            return;
        }
        if (!simulate) {
            inventory.setItem(index, source.copyWithCount(destination.getCount() + amount));
            inventory.setChanged();
        }
        cir.setReturnValue(amount == source.getCount() ? ItemStack.EMPTY : source.copyWithCount(source.getCount() - amount));
    }

    @Inject(method = "getSlotLimit", at = @At("RETURN"), cancellable = true)
    private void runicskills$limit(int index, CallbackInfoReturnable<Integer> cir) {
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return;
        int nativeLimit = cir.getReturnValue();
        if (nativeLimit < 64) return;
        if (getInv() instanceof Inventory inventory && PlayerStackPolicy.playerSlot(inventory, index)) {
            int rank = PlayerStackPolicy.rank(inventory.player);
            if (rank > 0) {
                cir.setReturnValue(Math.max(nativeLimit, 64 * (1 + rank)));
            }
        }
    }
}
