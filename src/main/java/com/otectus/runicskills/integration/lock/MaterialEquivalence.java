package com.otectus.runicskills.integration.lock;

import java.util.Map;
import java.util.Objects;

/**
 * Pure comparisons behind {@link NativeMaterialLocks}' modded-material evidence: whether a modded tool
 * tier is a vanilla tier under another class, and which vanilla armour material is the lightest one
 * that a modded armour piece does not exceed in its own slot. No registry or game state is read here,
 * so the rules are unit-tested with literal numbers.
 *
 * <p>Both rules only ever answer with a vanilla identity whose numbers the modded item does not beat,
 * so a modded item can never be gated more leniently than the vanilla item it is equivalent to.
 */
public final class MaterialEquivalence {

    /**
     * The numbers a 1.21.1 {@code Tier} exposes. Instead of the pre-1.20.5 harvest level integer,
     * 1.21.1 uses the block tag of blocks incorrect for drops alongside durability, speed, damage,
     * and enchantability.
     */
    public record TierStats(
            String incorrectBlocksTag, int uses, float speed, float attackDamageBonus, int enchantmentValue) {}

    /** One armour piece: its defence in its own slot, and the material's toughness and knockback resistance. */
    public record ArmorStats(int defense, float toughness, float knockbackResistance) {

        boolean notAbove(ArmorStats other) {
            return defense <= other.defense && toughness <= other.toughness + EPSILON
                    && knockbackResistance <= other.knockbackResistance + EPSILON;
        }
    }

    private static final float EPSILON = 1.0e-4f;

    private MaterialEquivalence() {}

    /**
     * The reference whose properties equal {@code tier} in every field, or {@code null}. Epic Knights'
     * {@code ModItemTier.WOOD} and {@code STONE}, for example, copy {@code Tiers.WOOD} and
     * {@code Tiers.STONE} field for field.
     */
    public static <K> K sameTier(TierStats tier, Map<K, TierStats> references) {
        for (Map.Entry<K, TierStats> entry : references.entrySet()) {
            TierStats ref = entry.getValue();
            if (Objects.equals(tier.incorrectBlocksTag(), ref.incorrectBlocksTag())
                    && tier.uses() == ref.uses()
                    && Math.abs(tier.speed() - ref.speed()) < EPSILON
                    && Math.abs(tier.attackDamageBonus() - ref.attackDamageBonus()) < EPSILON
                    && tier.enchantmentValue() == ref.enchantmentValue()) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * The first reference, in the iteration order given (lightest first), that is at least as strong
     * as {@code piece} in defence, toughness and knockback resistance; {@code null} when none is.
     */
    public static <K> K lightestDominating(ArmorStats piece, Map<K, ArmorStats> lightestFirst) {
        for (Map.Entry<K, ArmorStats> entry : lightestFirst.entrySet()) {
            if (piece.notAbove(entry.getValue())) return entry.getKey();
        }
        return null;
    }
}
