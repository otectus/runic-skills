package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player-inventory insertion under Pack Mule, and bounded death-drop ownership.
 *
 * <p>Mixed duties, so the class stays applied whoever owns the stack representation. The three
 * capacity hooks pass through untouched whenever Pack Mule is deferred OR does not boost the
 * specific stack/slot (unless an existing over-limit stack needs negative-arithmetic protection).
 * {@code runicskills$deathDrops} bounds entity splits per call and recovers exact unreturned
 * balances so huge stacks never spawn unbounded entities or vanish on refused drops.
 */
@Mixin(Inventory.class)
public abstract class MixInventory {
    @Inject(method = "hasRemainingSpaceForItem", at = @At("HEAD"), cancellable = true)
    private void runicskills$remaining(ItemStack destination, ItemStack source, CallbackInfoReturnable<Boolean> cir) {
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return;
        Inventory inventory = (Inventory) (Object) this;
        int capacity = PlayerStackPolicy.capacity(inventory.player, source);
        int natural = source.getMaxStackSize();
        if (capacity <= natural && destination.getCount() <= natural) return;
        cir.setReturnValue(!destination.isEmpty() && ItemStack.isSameItemSameTags(destination, source)
                && destination.isStackable() && destination.getCount() < capacity);
    }

    @Inject(method = "addResource(ILnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void runicskills$insert(int index, ItemStack source, CallbackInfoReturnable<Integer> cir) {
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return;
        Inventory inventory = (Inventory) (Object) this;
        if (!PlayerStackPolicy.playerSlot(inventory, index)) return;
        ItemStack destination = inventory.getItem(index);
        int capacity = PlayerStackPolicy.capacity(inventory, index, source);
        int natural = source.getMaxStackSize();
        // Pass through untouched when Pack Mule grants no boost and neither stack is already over-limit.
        if (capacity <= natural && source.getCount() <= natural && destination.getCount() <= natural) return;
        int amount = destination.isEmpty() || ItemStack.isSameItemSameTags(destination, source)
                ? StackCapacityMath.insertable(source.getCount(), destination.getCount(), capacity) : 0;
        if (amount > 0) {
            if (destination.isEmpty()) {
                destination = source.copyWithCount(amount);
                inventory.setItem(index, destination);
            } else {
                destination.grow(amount);
            }
            destination.setPopTime(5);
        }
        cir.setReturnValue(source.getCount() - amount);
    }

    @WrapOperation(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int runicskills$returnCapacity(ItemStack stack, Operation<Integer> original) {
        int base = original.call(stack);
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity() || base != 64) return base;
        int boosted = PlayerStackPolicy.capacity(((Inventory) (Object) this).player, stack);
        return boosted > base ? boosted : base;
    }

    @WrapOperation(method = "dropAll", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity runicskills$deathDrops(Player player, ItemStack source, boolean around, boolean name,
            Operation<ItemEntity> original) {
        if (source.isEmpty()) return original.call(player, source, around, name);
        int natural = Math.max(1, source.getMaxStackSize());
        if (source.getCount() <= natural) {
            return original.call(player, source, around, name);
        }
        ItemEntity first = null;
        int left = source.getCount();
        int spawnedChunks = 0;
        while (left > 0 && spawnedChunks < InventoryReconciliation.MAX_SPLIT_DROPS_PER_CALL) {
            int partCount = Math.min(left, natural);
            ItemStack part = source.copyWithCount(partCount);
            ItemStack snapshot = part.copy();
            long ownedBefore = player.level().isClientSide() ? 0L : InventoryReconciliation.countMatchingOwned(player, snapshot);
            ItemEntity entity = original.call(player, part, around, name);
            boolean refused = !player.level().isClientSide()
                    && (entity == null || (!entity.isAddedToWorld() && player.captureDrops() == null && !entity.getItem().isEmpty()));
            if (refused) {
                long ownedAfter = InventoryReconciliation.countMatchingOwned(player, snapshot);
                long returned = Math.max(0L, ownedAfter - ownedBefore);
                long missing = Math.max(0L, (long) partCount - returned);
                if (missing > 0L) InventoryReconciliation.recoverExact(player, snapshot, missing);
            } else if (first == null) {
                first = entity;
            }
            left -= partCount;
            spawnedChunks++;
        }
        if (left > 0 && !player.level().isClientSide()) {
            // Bound entity creation on very large foreign stacks; persist exact remainder losslessly.
            InventoryReconciliation.recoverExact(player, source, left);
        }
        return first;
    }
}
