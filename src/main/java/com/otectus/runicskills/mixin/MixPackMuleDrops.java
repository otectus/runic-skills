package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.otectus.runicskills.common.inventory.InventoryReconciliation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * A tossed stack reaches the ground, is returned by a listener, or comes back to its owner via
 * bounded lossless recovery.
 *
 * <p>Applied under every stack representation despite the name. Before delegating each chunk, the
 * player's current owned count for that item is measured so a listener that cancels
 * {@code ItemTossEvent} and returns the item to the player itself never causes duplication, while
 * a canceled toss or refused spawn that leaves the item unreturned is recovered losslessly.
 */
@Mixin(Player.class)
public abstract class MixPackMuleDrops {
    @WrapMethod(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;")
    private ItemEntity runicskills$splitToss(ItemStack source, boolean name, Operation<ItemEntity> original) {
        if (source == null || source.isEmpty()) return original.call(source, name);
        int natural = Math.max(1, source.getMaxStackSize());
        Player player = (Player) (Object) this;
        if (source.getCount() <= natural) {
            int expected = source.getCount();
            ItemStack owned = source.copy();
            long before = player.level().isClientSide() ? 0L : InventoryReconciliation.countMatchingOwned(player, owned);
            ItemEntity entity = original.call(source, name);
            boolean refused = !player.level().isClientSide()
                    && (entity == null || (!entity.isAddedToWorld() && player.captureDrops() == null && !entity.getItem().isEmpty()));
            if (refused) {
                long after = InventoryReconciliation.countMatchingOwned(player, owned);
                long returned = Math.max(0L, after - before);
                long missing = Math.max(0L, (long) expected - returned);
                if (missing > 0L) InventoryReconciliation.recoverExact(player, owned, missing);
            }
            return entity;
        }
        ItemEntity first = null;
        int left = source.getCount();
        int spawnedChunks = 0;
        while (left > 0 && spawnedChunks < InventoryReconciliation.MAX_SPLIT_DROPS_PER_CALL) {
            int partCount = Math.min(left, natural);
            ItemStack part = source.copyWithCount(partCount);
            ItemStack snapshot = part.copy();
            long before = player.level().isClientSide() ? 0L : InventoryReconciliation.countMatchingOwned(player, snapshot);
            ItemEntity entity = original.call(part, name);
            boolean refused = !player.level().isClientSide()
                    && (entity == null || (!entity.isAddedToWorld() && player.captureDrops() == null && !entity.getItem().isEmpty()));
            if (refused) {
                long after = InventoryReconciliation.countMatchingOwned(player, snapshot);
                long returned = Math.max(0L, after - before);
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
