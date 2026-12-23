package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.migration.LegacyItemData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Function;

/**
 * Lossless persistence for stacks Runic Skills stores (Pack Mule recovery records, operator export
 * files, and NeoForge 1.21.1 player-inventory slot sidecar migration).
 *
 * <p><b>Inventory slot migration:</b> Runic Skills writes oversized NeoForge player slots as native
 * {@code count = 99} with the true integer beside it under {@link #COUNT} ({@code runicskills:count}).
 * When a world transitions to a foreign stack provider (Bigger Stacks, All Stacks Infinite, Bigstacks,
 * Stackcraft, Stack Size Tweaks), {@link #loadInventorySlot} STILL recognizes genuine legacy
 * {@code runicskills:count} sidecars independently of current write ownership, validates numeric types
 * and bounds as {@code long} before narrowing, restores the total exactly once (never additively),
 * and lets the next save write cleanly in the active foreign provider's native format. When no
 * {@code runicskills:count} sidecar is present under a foreign provider, native records are delegated
 * straight to the active codec without enforcing Runic's {@code 1_048_576} ceiling. Ambiguous or
 * conflicting records are preserved verbatim via {@link StackDataRecovery#preserveAmbiguous} with an
 * explicit log explanation.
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

        long count;
        if (tag.contains(COUNT)) {
            if (!tag.contains(COUNT, Tag.TAG_ANY_NUMERIC)) {
                RunicSkills.getLOGGER().error("Refusing a Runic stack record with non-numeric {}: {}", COUNT, tag);
                StackDataRecovery.preserveAmbiguous(tag, "non-numeric " + COUNT + " in recovery record");
                return ItemStack.EMPTY;
            }
            count = tag.getLong(COUNT);
        } else if (tag.contains("count", Tag.TAG_ANY_NUMERIC)) {
            count = tag.getLong("count");
        } else {
            return ItemStack.EMPTY;
        }

        if (count < 1L || count > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing a Runic stack record with count {}: {}", count, tag);
            if (count > StackCapacityMath.MAX_SERIALIZED_COUNT) StackDataRecovery.preserveInvalid(tag);
            return ItemStack.EMPTY;
        }
        CompoundTag identity = tag.copy();
        identity.remove(COUNT);
        identity.putInt("count", 1);
        ItemStack stack = ItemStack.parseOptional(registries, identity);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        stack.setCount((int) count);
        return stack;
    }

    /** Convenience overload consuming the active startup representation decision. */
    public static Optional<ItemStack> loadInventorySlot(CompoundTag slot, HolderLookup.Provider registries,
            Function<Tag, Optional<ItemStack>> nativeParse) {
        return loadInventorySlot(slot, registries, nativeParse, StackRepresentationProvider.decision());
    }

    /**
     * Loads one player-inventory slot compound while respecting provider transitions in both
     * directions (Runic -> foreign provider and foreign provider / Forge -> Runic).
     */
    public static Optional<ItemStack> loadInventorySlot(CompoundTag slot, HolderLookup.Provider registries,
            Function<Tag, Optional<ItemStack>> nativeParse,
            StackRepresentationProvider.Decision decision) {
        if (slot == null) return Optional.empty();
        StackRepresentationProvider.Decision activeDecision = decision != null
                ? decision : StackRepresentationProvider.decision();

        boolean hasSidecarKey = slot.contains(COUNT);
        boolean hasNumericNative = slot.contains("count", Tag.TAG_ANY_NUMERIC);
        long nativeLong = hasNumericNative ? slot.getLong("count") : 1L;

        // ── Path A: Explicit runicskills:count sidecar present ──────────────────────────────────
        // Recognized independently of current write ownership so switching from Runic to a foreign
        // provider never silently truncates a 256-stack down to native 99.
        if (hasSidecarKey && activeDecision.readsLegacyRunicSaves()) {
            if (!slot.contains(COUNT, Tag.TAG_ANY_NUMERIC)) {
                return handleAmbiguousSidecar(slot, nativeLong, activeDecision, nativeParse,
                        "non-numeric " + COUNT + " sidecar");
            }
            long sidecarLong = slot.getLong(COUNT);
            if (sidecarLong < 1L || sidecarLong > StackCapacityMath.MAX_SERIALIZED_COUNT) {
                return handleAmbiguousSidecar(slot, nativeLong, activeDecision, nativeParse,
                        "out-of-bounds " + COUNT + " value " + sidecarLong
                                + " (expected 1.." + StackCapacityMath.MAX_SERIALIZED_COUNT + ")");
            }
            // Detect conflicting records rather than guessing or computing an additive sum:
            //   1) A foreign provider wrote native count > 99 that disagrees with a stale sidecar.
            //   2) Native count was modified below 99 (or omitted as 1) while sidecar still claims > 99.
            if (hasNumericNative && nativeLong > StackCapacityMath.NATIVE_CODEC_MAX_COUNT && nativeLong != sidecarLong) {
                return handleAmbiguousSidecar(slot, nativeLong, activeDecision, nativeParse,
                        "conflicting counts: native count=" + nativeLong + " disagrees with " + COUNT + "=" + sidecarLong);
            }
            if (sidecarLong > StackCapacityMath.NATIVE_CODEC_MAX_COUNT
                    && (!hasNumericNative || nativeLong < StackCapacityMath.NATIVE_CODEC_MAX_COUNT)) {
                return handleAmbiguousSidecar(slot, nativeLong, activeDecision, nativeParse,
                        "ambiguous sidecar: native count=" + (hasNumericNative ? String.valueOf(nativeLong) : "<omitted/1>")
                                + " is below 99 while " + COUNT + "=" + sidecarLong);
            }

            // Genuine Runic sidecar (or agreeing counts): restore the exact total ONCE, preserving
            // all registry-aware item components through the active parser.
            int safeParseCount = (int) Math.min(sidecarLong, (long) StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
            CompoundTag identity = slot.copy();
            identity.remove(COUNT);
            identity.putInt("count", safeParseCount);
            int exactTotal = (int) sidecarLong;
            return nativeParse.apply(identity).map(stack -> {
                stack.setCount(exactTotal);
                return stack;
            });
        }

        // ── Path B: No Runic sidecar — foreign provider owns save format ────────────────────────
        // Delegate untouched so foreign providers (Bigger Stacks, Bigstacks, Stackcraft up to
        // 1,073,741,823, Stack Size Tweaks up to 1,000,000,000, All Stacks Infinite) parse their
        // own records without Runic imposing its 1,048,576 ceiling.
        if (!activeDecision.ownsSaveCountWrites()) {
            return nativeParse.apply(slot);
        }

        // ── Path C: No sidecar and Runic owns save format ───────────────────────────────────────
        // Handles vanilla slots (<= 99), Forge 1.20.1 migrated slots (> 99), and reverse
        // transitions from a foreign provider back to Runic.
        if (!hasNumericNative || nativeLong <= StackCapacityMath.NATIVE_CODEC_MAX_COUNT) {
            return nativeParse.apply(slot);
        }
        if (nativeLong > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing an inventory count of {} (above the Runic representation bound {}); preserving original NBT and keeping native cap: {}",
                    nativeLong, StackCapacityMath.MAX_SERIALIZED_COUNT, slot);
            StackDataRecovery.preserveInvalid(slot);
            CompoundTag clamped = slot.copy();
            clamped.remove(COUNT);
            clamped.putInt("count", StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
            return nativeParse.apply(clamped);
        }
        CompoundTag identity = slot.copy();
        identity.remove(COUNT);
        identity.putInt("count", StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
        int exactTotal = (int) nativeLong;
        return nativeParse.apply(identity).map(stack -> {
            stack.setCount(exactTotal);
            return stack;
        });
    }

    private static Optional<ItemStack> handleAmbiguousSidecar(CompoundTag slot, long nativeLong,
            StackRepresentationProvider.Decision decision,
            Function<Tag, Optional<ItemStack>> nativeParse,
            String reason) {
        RunicSkills.getLOGGER().error("Ambiguous inventory slot record ({}); preserving raw NBT and stripping conflicting {} sidecar",
                reason, COUNT);
        StackDataRecovery.preserveAmbiguous(slot, reason);
        CompoundTag fallback = slot.copy();
        fallback.remove(COUNT);
        if (decision.ownsSaveCountWrites() && nativeLong > StackCapacityMath.NATIVE_CODEC_MAX_COUNT) {
            fallback.putInt("count", StackCapacityMath.NATIVE_CODEC_MAX_COUNT);
        }
        return nativeParse.apply(fallback);
    }

    /** A Forge 1.20.1 record: {@code Count} (capital C), possibly an int above a byte's range. */
    public static boolean isLegacy(CompoundTag tag) {
        return tag.contains("Count") && !tag.contains("count") && !tag.contains(COUNT);
    }

    private static ItemStack loadLegacy(CompoundTag legacy, HolderLookup.Provider registries) {
        if (!legacy.contains("Count", Tag.TAG_ANY_NUMERIC)) {
            RunicSkills.getLOGGER().error("Refusing a Forge-era stack record with non-numeric Count: {}", legacy);
            StackDataRecovery.preserveAmbiguous(legacy, "non-numeric legacy Count");
            return ItemStack.EMPTY;
        }
        long count = legacy.getLong("Count");
        if (count < 1L || count > StackCapacityMath.MAX_SERIALIZED_COUNT) {
            RunicSkills.getLOGGER().error("Refusing a Forge-era stack record with count {}: {}", count, legacy);
            if (count > StackCapacityMath.MAX_SERIALIZED_COUNT) StackDataRecovery.preserveInvalid(legacy);
            return ItemStack.EMPTY;
        }
        // The fixer only understands vanilla's byte-sized Count; give it 1 and restore the real count.
        CompoundTag single = legacy.copy();
        single.putByte("Count", (byte) 1);
        int exactCount = (int) count;
        return LegacyItemData.fromLegacyStack(single, registries).map(stack -> {
            stack.setCount(exactCount);
            return stack;
        }).orElse(ItemStack.EMPTY);
    }
}
