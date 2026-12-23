package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.RunicStackCodec;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Player-inventory insertion under Pack Mule, sidecar save/migration, and bounded death-drop ownership.
 *
 * <p>Mixed duties, so the class stays applied whoever owns the stack representation.
 * {@code runicskills$saveCount} writes {@code runicskills:count} sidecars ONLY while Runic owns
 * save-count writes. {@code runicskills$loadCount} ALWAYS delegates {@link CompoundTag} slot
 * records through {@link RunicStackCodec#loadInventorySlot} so a world transitioning from Runic to
 * a foreign provider still migrates genuine {@code runicskills:count} sidecars losslessly (256
 * total instead of 99), while foreign native records without sidecars pass straight to the active
 * codec without Runic's {@code 1_048_576} ceiling.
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
        cir.setReturnValue(!destination.isEmpty() && ItemStack.isSameItemSameComponents(destination, source)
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
        if (capacity <= natural && source.getCount() <= natural && destination.getCount() <= natural) return;
        int amount = destination.isEmpty() || ItemStack.isSameItemSameComponents(destination, source)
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

    // ---- Persistence (NeoForge 1.21.1) -------------------------------------------------------------

    @WrapOperation(method = "save(Lnet/minecraft/nbt/ListTag;)Lnet/minecraft/nbt/ListTag;", require = 3,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;save(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;"))
    private Tag runicskills$saveCount(ItemStack stack, HolderLookup.Provider registries, Tag slotTag, Operation<Tag> original) {
        if (!StackRepresentationProvider.decision().ownsSaveCountWrites()
                || stack.getCount() <= StackCapacityMath.NATIVE_CODEC_MAX_COUNT) {
            return original.call(stack, registries, slotTag);
        }
        Tag written = original.call(stack.copyWithCount(StackCapacityMath.NATIVE_CODEC_MAX_COUNT), registries, slotTag);
        if (written instanceof CompoundTag compound) {
            compound.putInt(RunicStackCodec.COUNT, stack.getCount());
        }
        return written;
    }

    @WrapOperation(method = "load(Lnet/minecraft/nbt/ListTag;)V", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;parse(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Ljava/util/Optional;"))
    private Optional<ItemStack> runicskills$loadCount(HolderLookup.Provider registries, Tag slotTag,
                                                      Operation<Optional<ItemStack>> original) {
        if (!(slotTag instanceof CompoundTag compound)) {
            return original.call(registries, slotTag);
        }
        return RunicStackCodec.loadInventorySlot(compound, registries,
                tag -> original.call(registries, tag),
                StackRepresentationProvider.decision());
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
                    && (entity == null || (!entity.isAddedToLevel() && player.captureDrops() == null && !entity.getItem().isEmpty()));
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
            InventoryReconciliation.recoverExact(player, source, left);
        }
        return first;
    }
}
