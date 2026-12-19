package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player-inventory insertion under Pack Mule, and death-drop ownership.
 *
 * <p>Mixed duties, so the class stays applied whoever owns the stack representation. The three
 * capacity hooks cancel vanilla and substitute their own arithmetic, which would also step over a
 * foreign provider's {@code Inventory.getMaxStackSize()} rewrite — each returns without cancelling
 * when the perk is deferred. {@code runicskills$deathDrops} is not a capacity hook: it keeps a stack
 * that is larger than its own native maximum from vanishing on death, and it hands a refused drop
 * back to its owner, which matters under every provider and at every count.
 */
@Mixin(Inventory.class)
public abstract class MixInventory {
    @Inject(method = "hasRemainingSpaceForItem", at = @At("HEAD"), cancellable = true)
    private void runicskills$remaining(ItemStack destination, ItemStack source, CallbackInfoReturnable<Boolean> cir) {
        Inventory inventory = (Inventory) (Object) this;
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return;
        if (source.getMaxStackSize() != 64) return;
        cir.setReturnValue(!destination.isEmpty() && ItemStack.isSameItemSameComponents(destination, source)
                && destination.isStackable() && destination.getCount() < PlayerStackPolicy.capacity(inventory.player, source));
    }
    @Inject(method = "addResource(ILnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void runicskills$insert(int index, ItemStack source, CallbackInfoReturnable<Integer> cir) {
        Inventory inventory = (Inventory) (Object) this;
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return;
        ItemStack destination = inventory.getItem(index);
        if (source.getMaxStackSize() != 64 && source.getCount() <= source.getMaxStackSize()
                && destination.getCount() <= destination.getMaxStackSize()) return;
        int amount = destination.isEmpty() || ItemStack.isSameItemSameComponents(destination, source)
                ? StackCapacityMath.insertable(source.getCount(), destination.getCount(),
                    PlayerStackPolicy.capacity(inventory, index, source)) : 0;
        if (amount > 0) {
            if (destination.isEmpty()) { destination = source.copyWithCount(amount); inventory.setItem(index, destination); }
            else destination.grow(amount);
            destination.setPopTime(5);
        }
        cir.setReturnValue(source.getCount() - amount);
    }
    @WrapOperation(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int runicskills$returnCapacity(ItemStack stack, Operation<Integer> original) {
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return original.call(stack);
        return PlayerStackPolicy.capacity(((Inventory) (Object) this).player, stack);
    }
    // ---- Persistence (NeoForge 1.21.1) -------------------------------------------------------------
    //
    // Inventory.save writes each slot with ItemStack#save, i.e. ItemStack.CODEC, whose count is
    // 1..99; a Pack Mule stack of 100..256 would make the player's save throw. Rather than widen that
    // codec for every stack in the game (which would turn serialization into permission to hold
    // oversized stacks anywhere), the owner's own inventory record carries the count Runic Skills
    // granted: the native fields at min(count, 99), so the record stays vanilla-readable, and the true
    // count beside them under RunicStackCodec.COUNT. Loading restores it within the representation's
    // bound and never invents items from a malformed value; normalization on login
    // (InventoryReconciliation) then fits it to the owner's current rank.

    @WrapOperation(method = "save(Lnet/minecraft/nbt/ListTag;)Lnet/minecraft/nbt/ListTag;", require = 3,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;save(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;"))
    private Tag runicskills$saveCount(ItemStack stack, HolderLookup.Provider registries, Tag slotTag, Operation<Tag> original) {
        if (!StackRepresentationProvider.selected().ownsNbtCount() || stack.getCount() <= StackCapacityMath.NATIVE_CODEC_MAX_COUNT)
            return original.call(stack, registries, slotTag);
        Tag written = original.call(stack.copyWithCount(StackCapacityMath.NATIVE_CODEC_MAX_COUNT), registries, slotTag);
        if (written instanceof CompoundTag compound) compound.putInt(com.otectus.runicskills.common.inventory.RunicStackCodec.COUNT, stack.getCount());
        return written;
    }

    @WrapOperation(method = "load(Lnet/minecraft/nbt/ListTag;)V", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;parse(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Ljava/util/Optional;"))
    private java.util.Optional<ItemStack> runicskills$loadCount(HolderLookup.Provider registries, Tag slotTag,
                                                                Operation<java.util.Optional<ItemStack>> original) {
        if (!StackRepresentationProvider.selected().ownsNbtCount() || !(slotTag instanceof CompoundTag compound))
            return original.call(registries, slotTag);
        return com.otectus.runicskills.common.inventory.RunicStackCodec.loadInventorySlot(compound, registries,
                tag -> original.call(registries, tag));
    }

    @WrapOperation(method = "dropAll", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private net.minecraft.world.entity.item.ItemEntity runicskills$deathDrops(net.minecraft.world.entity.player.Player player,
            ItemStack source, boolean around, boolean name, Operation<net.minecraft.world.entity.item.ItemEntity> original) {
        int natural = Math.max(1, source.getMaxStackSize());
        if (source.getCount() <= natural) return original.call(player, source, around, name);
        net.minecraft.world.entity.item.ItemEntity first = null;
        for (int left = source.getCount(); left > 0; left -= Math.min(left, natural)) {
            ItemStack part = source.copyWithCount(Math.min(left, natural));
            var entity = original.call(player, part, around, name);
            if (entity == null || (!player.level().isClientSide() && !entity.isAddedToLevel() && player.captureDrops() == null)) com.otectus.runicskills.common.inventory.InventoryReconciliation.recover(player, part);
            else if (first == null) first = entity;
        }
        return first;
    }

}
