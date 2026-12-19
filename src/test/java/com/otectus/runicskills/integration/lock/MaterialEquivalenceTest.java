package com.otectus.runicskills.integration.lock;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The modded-material evidence behind {@link NativeMaterialLocks} (2.4.1), with the numbers of the
 * vanilla tiers and armour materials and of the Epic Knights / Addon / Japanese Armory items inspected
 * for it (defence order boots, leggings, chestplate, helmet).
 */
class MaterialEquivalenceTest {

    private static final Map<String, MaterialEquivalence.TierStats> TIERS = new LinkedHashMap<>();
    static {
        TIERS.put("WOOD", new MaterialEquivalence.TierStats("minecraft:incorrect_for_wooden_tool", 59, 2.0f, 0.0f, 15));
        TIERS.put("STONE", new MaterialEquivalence.TierStats("minecraft:incorrect_for_stone_tool", 131, 4.0f, 1.0f, 5));
        TIERS.put("IRON", new MaterialEquivalence.TierStats("minecraft:incorrect_for_iron_tool", 250, 6.0f, 2.0f, 14));
        TIERS.put("DIAMOND", new MaterialEquivalence.TierStats("minecraft:incorrect_for_diamond_tool", 1561, 8.0f, 3.0f, 10));
        TIERS.put("GOLD", new MaterialEquivalence.TierStats("minecraft:incorrect_for_gold_tool", 32, 12.0f, 0.0f, 22));
        TIERS.put("NETHERITE", new MaterialEquivalence.TierStats("minecraft:incorrect_for_netherite_tool", 2031, 9.0f, 4.0f, 15));
    }

    /** Vanilla chestplate and boots numbers, lightest lock first. */
    private static Map<String, MaterialEquivalence.ArmorStats> armor(boolean chest) {
        Map<String, MaterialEquivalence.ArmorStats> refs = new LinkedHashMap<>();
        refs.put("LEATHER", new MaterialEquivalence.ArmorStats(chest ? 3 : 1, 0f, 0f));
        refs.put("CHAIN", new MaterialEquivalence.ArmorStats(chest ? 5 : 1, 0f, 0f));
        refs.put("GOLD", new MaterialEquivalence.ArmorStats(chest ? 5 : 1, 0f, 0f));
        refs.put("IRON", new MaterialEquivalence.ArmorStats(chest ? 6 : 2, 0f, 0f));
        refs.put("DIAMOND", new MaterialEquivalence.ArmorStats(chest ? 8 : 3, 2f, 0f));
        refs.put("NETHERITE", new MaterialEquivalence.ArmorStats(chest ? 8 : 3, 3f, 0.1f));
        return refs;
    }

    @Test
    void aTierCopiedFieldForFieldIsThatTier() {
        // Epic Knights' ModItemTier.WOOD / STONE are built from Tiers.WOOD / STONE.
        assertEquals("WOOD", MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_wooden_tool", 59, 2.0f, 0.0f, 15), TIERS));
        assertEquals("STONE", MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_stone_tool", 131, 4.0f, 1.0f, 5), TIERS));
    }

    @Test
    void aTierThatDiffersInAnyFieldIsNotEvidence() {
        // Epic Knights' steel (iron tag, 400, 6.0, 2.5, 14) and Japanese Armory's tonfa tier (stone tag, 100, 4.0, 1.7, 2).
        assertNull(MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_iron_tool", 400, 6.0f, 2.5f, 14), TIERS));
        assertNull(MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_stone_tool", 100, 4.0f, 1.7f, 2), TIERS));
        // Same tag as stone, one more use: not stone.
        assertNull(MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_stone_tool", 132, 4.0f, 1.0f, 5), TIERS));
        // Different incorrect-blocks tag even with matching numbers: not equivalent.
        assertNull(MaterialEquivalence.sameTier(
                new MaterialEquivalence.TierStats("minecraft:incorrect_for_iron_tool", 131, 4.0f, 1.0f, 5), TIERS));
    }

    @Test
    void clothArmourIsLeather() {
        // Gambeson chest 3, tunic chest 1, kimono sash 1: no stronger than a leather tunic.
        for (int defense : new int[]{3, 1}) {
            assertEquals("LEATHER", MaterialEquivalence.lightestDominating(
                    new MaterialEquivalence.ArmorStats(defense, 0f, 0f), armor(true)));
        }
        // Gambeson and tunic boots: 1.
        assertEquals("LEATHER", MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(1, 0f, 0f), armor(false)));
    }

    @Test
    void heavierPiecesTakeTheLightestVanillaMaterialThatCoversThem() {
        // Addon chained gambeson chest: 4 defence and 0.2 toughness; only diamond has any toughness.
        assertEquals("DIAMOND", MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(4, 0.2f, 0f), armor(true)));
        // Its boots without the toughness: 2 defence is iron boots.
        assertEquals("IRON", MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(2, 0f, 0f), armor(false)));
        // Japanese Armory shinobi chest: 7 defence, toughness 1.4, knockback resistance 0.2 - above
        // every vanilla chestplate's knockback resistance, so no evidence and the namespace fallback stays.
        assertNull(MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(7, 1.4f, 0.2f), armor(true)));
    }

    @Test
    void armourAboveEveryVanillaMaterialIsNotEvidence() {
        assertNull(MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(9, 0f, 0f), armor(true)));
        assertNull(MaterialEquivalence.lightestDominating(new MaterialEquivalence.ArmorStats(3, 4f, 0f), armor(true)));
    }

    @Test
    void woodenBowEvidenceIsPerNamespace() {
        NativeMaterialLocks.Evidence evidence = new NativeMaterialLocks.Evidence(true, Set.of("magistuarmory"));
        assertTrue(evidence.woodenBow("magistuarmory:longbow"));
        assertFalse(evidence.woodenBow("epic_knights_ice_and_fire:dragonbone_longbow"));
        assertFalse(NativeMaterialLocks.Evidence.NONE.woodenBow("magistuarmory:longbow"));
    }
}
