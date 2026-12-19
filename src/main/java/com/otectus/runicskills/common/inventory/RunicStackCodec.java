package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.migration.LegacyItemData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * Lossless persistence for stacks Runic Skills itself stores: Pack Mule recovery records and the
 * operator export files.
 *
 * <p>1.21's {@code ItemStack} codec limits {@code count} to 1..99, so a recovered 256-stack cannot be
 * written with {@code ItemStack#save}, and a record written by any other means cannot be read back with
 * {@code ItemStack#parse}. This writes the stack's identity (item and components) through the vanilla
 * codec at count 1, so every registry-aware component encodes exactly as vanilla would, and the real
 * count beside it under {@link #COUNT}. Reading reverses that and validates the count against Runic's
 * representation bound before allocating anything: a negative, zero or oversized count is refused, never
 * turned into items.
 *
 * <p>A record from the Forge 1.20.1 line ({@code {id, Count, tag}}, with an int {@code Count} above
 * 127) is recognised by its shape and goes through {@link LegacyItemData} first, so recovery entries a
 * Forge save carried survive the conversion with their counts.
 */
public final class RunicStackCodec {
    /** The real count of a Runic-written record. */
    public static final String COUNT = "runicskills:count";

    private RunicStackCodec() {}

    public static CompoundTag save(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) return new CompoundTag();
        Tag identity = stack.copyWithCount(1).save(registries);
        CompoundTag tag = identity instanceof CompoundTag compound ? compound : new CompoundTag();
        tag.putInt(COUNT, stack.getCount());
        return tag;
    }

    /** The stored stack, or {@link ItemStack#EMPTY} for a record that does not decode or validate. */
    public static ItemStack load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null || tag.isEmpty()) return ItemStack.EMPTY;
        if (isLegacy(tag)) return loadLegacy(tag, registries);
        int count = tag.contains(COUNT, Tag.TAG_INT) ? tag.getInt(COUNT) : tag.getInt("count");
        if (count < 1 || count > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing a Runic stack record with count {}: {}", count, tag);
            if (count > StackCapacityMath.MAX_SERIALIZED_COUNT) StackDataRecovery.preserveInvalid(tag);
            return ItemStack.EMPTY;
        }
        CompoundTag identity = tag.copy();
        identity.remove(COUNT);
        identity.putInt("count", 1);
        ItemStack stack = ItemStack.parseOptional(registries, identity);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        stack.setCount(count);
        return stack;
    }

    /**
     * One slot of a player's saved inventory, as {@code MixInventory} wrote it: vanilla's fields with
     * the count at most {@link StackCapacityMath#NATIVE_CODEC_MAX_COUNT}, and the true count under
     * {@link #COUNT} when it was larger.
     *
     * <p>Also accepts a slot a Forge 1.20.1 save carried. Runic Skills' Forge representation stored the
     * Pack Mule count as an integer {@code Count}, which Minecraft's item data fixer turns into
     * {@code count}; above 99 vanilla's parse refuses it and the item would be dropped from the
     * inventory, so it is parsed at 99 and restored. Any count outside 1..{@link
     * StackCapacityMath#MAX_SERIALIZED_COUNT} is refused and the native value kept: nothing is created
     * from a malformed record.
     *
     * @param nativeParse vanilla's {@code ItemStack#parse} for a slot compound
     */
    public static java.util.Optional<ItemStack> loadInventorySlot(CompoundTag slot, HolderLookup.Provider registries,
            java.util.function.Function<Tag, java.util.Optional<ItemStack>> nativeParse) {
        if (slot == null) return java.util.Optional.empty();
        int requested = slot.contains(COUNT, Tag.TAG_INT) ? slot.getInt(COUNT)
                : slot.contains("count", Tag.TAG_ANY_NUMERIC) ? slot.getInt("count") : -1;
        boolean oversized = requested > StackCapacityMath.NATIVE_CODEC_MAX_COUNT;
        if (!oversized) return nativeParse.apply(slot);
        if (requested > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing an inventory count of {} (above the representation bound {}); keeping the native record: {}",
                    requested, StackCapacityMath.MAX_SERIALIZED_COUNT, slot);
            // The claimed count is lost on the next save, so the original record goes to disk first.
            StackDataRecovery.preserveInvalid(slot);
            CompoundTag clamped = slot.copy();
            clamped.remove(COUNT);
            if (clamped.getInt("count") > StackCapacityMath.NATIVE_CODEC_MAX_COUNT) clamped.putInt("count", StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
            return nativeParse.apply(clamped);
        }
        CompoundTag identity = slot.copy();
        identity.remove(COUNT);
        identity.putInt("count", StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
        return nativeParse.apply(identity).map(stack -> {
            stack.setCount(requested);
            return stack;
        });
    }

    /** A Forge 1.20.1 record: {@code Count} (capital C), possibly an int above a byte's range. */
    public static boolean isLegacy(CompoundTag tag) {
        return tag.contains("Count") && !tag.contains("count") && !tag.contains(COUNT);
    }

    private static ItemStack loadLegacy(CompoundTag legacy, HolderLookup.Provider registries) {
        int count = legacy.getInt("Count");
        if (count < 1 || count > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing a Forge-era stack record with count {}: {}", count, legacy);
            if (count > StackCapacityMath.MAX_SERIALIZED_COUNT) StackDataRecovery.preserveInvalid(legacy);
            return ItemStack.EMPTY;
        }
        // The fixer only understands vanilla's byte-sized Count; give it 1 and restore the real count.
        CompoundTag single = legacy.copy();
        single.putByte("Count", (byte) 1);
        return LegacyItemData.fromLegacyStack(single, registries).map(stack -> {
            stack.setCount(count);
            return stack;
        }).orElse(ItemStack.EMPTY);
    }
}
