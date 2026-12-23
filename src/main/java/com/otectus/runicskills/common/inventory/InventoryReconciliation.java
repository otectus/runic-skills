package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Bounded inventory reconciliation and lossless recovery storage. */
@Mod.EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class InventoryReconciliation {
    public static final String RECOVERY = "runicskills_pack_mule_recovery";
    /** Recovery records that did not decode, kept verbatim with owner and reason; never dropped. */
    public static final String RECOVERY_UNRESOLVED = "runicskills:pack_mule_unresolved";

    public static final int LIVE_BATCH_LIMIT = 128;
    public static final int UNRESOLVED_NBT_LIMIT = 4096;
    /** Maximum split ItemEntities spawned from a single oversized toss/death drop before persisting remainder. */
    public static final int MAX_SPLIT_DROPS_PER_CALL = 32;

    public record RetryResult(int resolved, int queuedForSpace, int remainingUnresolved) {}

    private InventoryReconciliation() {}

    /** Exact count of items matching {@code sample} currently held in the player's inventory and cursor. */
    public static long countMatchingOwned(Player player, ItemStack sample) {
        if (player == null || sample == null || sample.isEmpty()) return 0L;
        long total = 0L;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack held = inventory.getItem(slot);
            if (!held.isEmpty() && ItemStack.isSameItemSameTags(held, sample)) {
                total += held.getCount();
            }
        }
        if (player.containerMenu != null) {
            ItemStack cursor = player.containerMenu.getCarried();
            if (!cursor.isEmpty() && ItemStack.isSameItemSameTags(cursor, sample)) {
                total += cursor.getCount();
            }
        }
        return total;
    }

    /**
     * Persists an exact {@code long} item balance into bounded recovery records without spawning
     * floor drops or unbounded entities.
     */
    public static void recoverExact(Player player, ItemStack template, long remainingCount) {
        if (player == null || player.level().isClientSide() || template == null || template.isEmpty() || remainingCount <= 0L) {
            return;
        }
        int maxChunk = Math.max(1, Math.min(StackCapacityMath.MAX_SERIALIZED_COUNT,
                StackRepresentationProvider.decision().maxRepresentableCount()));
        long left = remainingCount;
        while (left > 0L) {
            int chunk = (int) Math.min(left, (long) maxChunk);
            recover(player, template.copyWithCount(chunk));
            left -= chunk;
        }
    }

    public static int normalize(Player player, boolean nativeLimits) {
        Inventory inventory = player.getInventory();
        int remaining = 0;
        for (int sourceIndex = 0; sourceIndex <= inventory.getContainerSize(); sourceIndex++) {
            boolean cursor = sourceIndex == inventory.getContainerSize();
            ItemStack source = cursor
                    ? (player.containerMenu != null ? player.containerMenu.getCarried() : ItemStack.EMPTY)
                    : inventory.getItem(sourceIndex);
            if (source.isEmpty()) continue;
            int limit = nativeLimits ? source.getMaxStackSize()
                    : cursor ? PlayerStackPolicy.capacity(player, source)
                    : PlayerStackPolicy.capacity(inventory, sourceIndex, source);
            for (int destinationIndex = 0; source.getCount() > limit && destinationIndex < 36; destinationIndex++) {
                if (destinationIndex == sourceIndex) continue;
                ItemStack destination = inventory.getItem(destinationIndex);
                if (!destination.isEmpty() && !ItemStack.isSameItemSameTags(source, destination)) continue;
                int destinationLimit = nativeLimits ? source.getMaxStackSize()
                        : PlayerStackPolicy.capacity(inventory, destinationIndex, source);
                int amount = StackCapacityMath.insertable(source.getCount() - limit, destination.getCount(), destinationLimit);
                if (amount == 0) continue;
                if (destination.isEmpty()) inventory.setItem(destinationIndex, source.split(amount));
                else { destination.grow(amount); source.shrink(amount); }
                inventory.setChanged();
            }
            if (source.getCount() > limit) remaining++;
        }
        return remaining;
    }

    /** Only exceptional canceled transfers and bounded huge-stack remainders enter here. */
    public static void recover(Player player, ItemStack stack) {
        if (player == null || player.level().isClientSide() || stack == null || stack.isEmpty()) return;
        CompoundTag data = player.getPersistentData();
        ListTag pending = data.getList(RECOVERY, Tag.TAG_COMPOUND);
        // Bound the live recovery record. Exceptional overflow remains recoverable on disk,
        // with an explicit player notice instead of an unbounded invisible inventory.
        if (pending.size() >= LIVE_BATCH_LIMIT) {
            try {
                StackDataRecovery.exportCanceled(player, stack);
                return;
            } catch (IllegalStateException failure) {
                // Storage failure cannot erase an amount already removed by a native caller.
                // Retain emergency ownership in NBT; replay still processes at most 128 records.
                if (StackDataRecovery.shouldEmitRateLimitedWarning()) {
                    RunicSkills.getLOGGER().error("Recovery export failed; retaining emergency item ownership on player {}",
                            player.getUUID(), failure);
                }
            }
        }
        pending.add(stack.save(new CompoundTag()));
        data.put(RECOVERY, pending);
        player.sendSystemMessage(Component.translatable("message.runicskills.pack_mule.recovered"));
    }

    public static void restore(Player player) {
        restore(player, false);
    }

    public static void restore(Player player, boolean nativeLimits) {
        if (player == null) return;
        CompoundTag data = player.getPersistentData();
        if (!data.contains(RECOVERY, Tag.TAG_LIST)) return;
        ListTag pending = data.getList(RECOVERY, Tag.TAG_COMPOUND);
        if (pending.isEmpty()) {
            data.remove(RECOVERY);
            return;
        }

        // Round-robin rotation across the 128-entry processing budget: process up to LIVE_BATCH_LIMIT
        // head entries, then place untouched tail entries ahead of any unplaced head remainders so
        // later entries that CAN fit are never permanently starved behind full-slot items.
        int processCount = Math.min(LIVE_BATCH_LIMIT, pending.size());
        ListTag deferredHead = new ListTag();
        for (int i = 0; i < processCount; i++) {
            CompoundTag raw = pending.getCompound(i).copy();
            String declaredId = raw.getString("id");
            ItemStack stack = ItemStack.of(raw);
            if (stack.isEmpty()) {
                if (!declaredId.isBlank() && !"minecraft:air".equals(declaredId)) {
                    storeUnresolved(player, data, raw, "undecodable item record (" + declaredId + ")");
                }
                continue;
            }
            placeIntoPlayerInventory(player, stack, nativeLimits);
            if (!stack.isEmpty()) deferredHead.add(stack.save(new CompoundTag()));
        }

        ListTag nextPending = new ListTag();
        for (int i = processCount; i < pending.size(); i++) {
            nextPending.add(pending.getCompound(i));
        }
        for (int i = 0; i < deferredHead.size(); i++) {
            nextPending.add(deferredHead.getCompound(i));
        }
        if (nextPending.isEmpty()) data.remove(RECOVERY);
        else data.put(RECOVERY, nextPending);
    }

    /**
     * Explicit, idempotent retry for unresolved recovery records (for example after a missing
     * item's mod is reinstalled). Never runs automatically on tick. Each resolved entry is moved
     * into player inventory or the active recovery queue and removed from unresolved storage so a
     * second retry grants zero extras.
     */
    public static RetryResult retryUnresolved(Player player, boolean nativeLimits) {
        if (player == null) return new RetryResult(0, 0, 0);
        CompoundTag data = player.getPersistentData();
        if (!data.contains(RECOVERY_UNRESOLVED, Tag.TAG_LIST)) return new RetryResult(0, 0, 0);
        ListTag existing = data.getList(RECOVERY_UNRESOLVED, Tag.TAG_COMPOUND);
        if (existing.isEmpty()) {
            data.remove(RECOVERY_UNRESOLVED);
            return new RetryResult(0, 0, 0);
        }

        ListTag stillUnresolved = new ListTag();
        ListTag pending = data.getList(RECOVERY, Tag.TAG_COMPOUND);
        int resolved = 0;
        int queuedForSpace = 0;
        boolean touchedPending = false;

        for (int i = 0; i < existing.size(); i++) {
            CompoundTag entry = existing.getCompound(i);
            CompoundTag raw = extractRawUnresolved(entry);
            ItemStack stack = ItemStack.of(raw.copy());
            if (stack.isEmpty()) {
                stillUnresolved.add(entry.copy());
                continue;
            }
            placeIntoPlayerInventory(player, stack, nativeLimits);
            if (!stack.isEmpty()) {
                pending.add(stack.save(new CompoundTag()));
                touchedPending = true;
                queuedForSpace++;
            }
            resolved++;
        }

        if (touchedPending) data.put(RECOVERY, pending);
        if (stillUnresolved.isEmpty()) data.remove(RECOVERY_UNRESOLVED);
        else data.put(RECOVERY_UNRESOLVED, stillUnresolved);
        if (resolved > 0) player.getInventory().setChanged();
        return new RetryResult(resolved, queuedForSpace, stillUnresolved.size());
    }

    private static void placeIntoPlayerInventory(Player player, ItemStack stack, boolean nativeLimits) {
        // Explicit slots avoid vanilla Creative's discard-on-full behavior.
        Inventory inventory = player.getInventory();
        for (int slot = 0; !stack.isEmpty() && slot < 36; slot++) {
            ItemStack target = inventory.getItem(slot);
            if (!target.isEmpty() && !ItemStack.isSameItemSameTags(target, stack)) continue;
            int amount = StackCapacityMath.insertable(stack.getCount(), target.getCount(),
                    nativeLimits ? stack.getMaxStackSize() : PlayerStackPolicy.capacity(player, stack));
            if (amount == 0) continue;
            if (target.isEmpty()) inventory.setItem(slot, stack.split(amount));
            else { target.grow(amount); stack.shrink(amount); }
            inventory.setChanged();
        }
    }

    private static void storeUnresolved(Player player, CompoundTag data, CompoundTag rawRecord, String reason) {
        CompoundTag wrapped = wrapUnresolved(player.getUUID(), rawRecord, reason);
        ListTag unresolved = data.getList(RECOVERY_UNRESOLVED, Tag.TAG_COMPOUND);
        if (unresolved.size() >= UNRESOLVED_NBT_LIMIT) {
            try {
                StackDataRecovery.exportUnresolved(player, wrapped);
                player.sendSystemMessage(Component.translatable("message.runicskills.pack_mule.unresolved"));
                return;
            } catch (IllegalStateException failure) {
                // Durable export failed: retain ownership in NBT rather than dropping the record.
                if (StackDataRecovery.shouldEmitRateLimitedWarning()) {
                    RunicSkills.getLOGGER().error("Unresolved Pack Mule export failed for {}; retaining record in player NBT",
                            player.getUUID(), failure);
                }
            }
        }
        unresolved.add(wrapped);
        data.put(RECOVERY_UNRESOLVED, unresolved);
        if (StackDataRecovery.shouldEmitRateLimitedWarning()) {
            RunicSkills.getLOGGER().error("Pack Mule recovery record for {} ({}) could not be decoded ({}) and was preserved under {}",
                    player.getGameProfile().getName(), player.getUUID(), reason, RECOVERY_UNRESOLVED);
        }
        player.sendSystemMessage(Component.translatable("message.runicskills.pack_mule.unresolved"));
    }

    public static CompoundTag wrapUnresolved(UUID owner, CompoundTag rawRecord, String reason) {
        CompoundTag wrapped = new CompoundTag();
        wrapped.put("Record", rawRecord.copy());
        if (owner != null) wrapped.putUUID("Owner", owner);
        wrapped.putString("Reason", reason == null ? "undecodable item record" : reason);
        wrapped.putLong("Timestamp", System.currentTimeMillis());
        return wrapped;
    }

    public static CompoundTag extractRawUnresolved(CompoundTag entry) {
        if (entry == null) return new CompoundTag();
        if (entry.contains("Record", Tag.TAG_COMPOUND)) {
            return entry.getCompound("Record");
        }
        return entry;
    }

    public static int pendingRecoveryCount(Player player) {
        if (player == null) return 0;
        return player.getPersistentData().getList(RECOVERY, Tag.TAG_COMPOUND).size();
    }

    public static int unresolvedCount(Player player) {
        if (player == null) return 0;
        return player.getPersistentData().getList(RECOVERY_UNRESOLVED, Tag.TAG_COMPOUND).size();
    }

    public static int overNativeSlotCount(Player player) {
        if (player == null) return 0;
        int stacks = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getCount() > stack.getMaxStackSize()) stacks++;
        }
        if (player.containerMenu != null) {
            ItemStack cursor = player.containerMenu.getCarried();
            if (!cursor.isEmpty() && cursor.getCount() > cursor.getMaxStackSize()) stacks++;
        }
        return stacks;
    }

    /** Total over-limit slots plus active recovery records plus unresolved recovery records. */
    public static int nativeExcess(Player player) {
        return overNativeSlotCount(player) + pendingRecoveryCount(player) + unresolvedCount(player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer)
                || event.player.tickCount % 20 != 0 || !event.player.isAlive()) return;
        restore(event.player);
        // Reconcile only capacity this mod granted. When another provider owns the representation
        // Pack Mule is deferred, every limit on screen is somebody else's decision, and splitting
        // their stacks once a second would be this mod enforcing a rule it does not own.
        if (StackRepresentationProvider.decision().grantsPackMuleCapacity()) {
            normalize(event.player, false);
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        CompoundTag oldData = event.getOriginal().getPersistentData();
        CompoundTag newData = event.getEntity().getPersistentData();
        if (oldData.contains(RECOVERY)) {
            newData.put(RECOVERY, oldData.get(RECOVERY).copy());
        }
        if (oldData.contains(RECOVERY_UNRESOLVED)) {
            newData.put(RECOVERY_UNRESOLVED, oldData.get(RECOVERY_UNRESOLVED).copy());
        }
    }
}
