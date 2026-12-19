package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.config.models.LockItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure tiering and classification checks for Deeper and Darker and Epic Knights: Ice &amp; Fire
 * (Forge/registry-free).
 */
class DeeperDarkerLockRulesTest {

    private static LockItem.Skill skill(List<LockItem.Skill> skills, String name) {
        return skills.stream().filter(s -> name.equalsIgnoreCase(s.Skill.toString())).findFirst().orElse(null);
    }

    @Test
    void deeperDarkerResonariumIsDiamondTierAndWardenExceedsNetherite() {
        int resonarium = DeeperDarkerLockRules.tierBaseForPath("resonarium_sword");
        int warden = DeeperDarkerLockRules.tierBaseForPath("warden_sword");
        assertEquals(16, resonarium);
        assertEquals(26, warden);
        assertTrue(resonarium < 24 && 24 < warden, "Resonarium < Netherite (24) < Warden");

        assertEquals(26, skill(LockGen.classifyGear("warden_chestplate", warden, 1.0f), "endurance").Level);
        assertEquals(16, skill(LockGen.classifyGear("resonarium_pickaxe", resonarium, 1.0f), "building").Level);
    }

    @Test
    void deeperDarkerSpecialItemsAndMaterials() {
        List<LockItem.Skill> elytra = DeeperDarkerLockRules.classifySpecial("soul_elytra", 1.0f);
        assertNotNull(elytra);
        assertEquals(30, skill(elytra, "dexterity").Level);

        List<LockItem.Skill> staff = DeeperDarkerLockRules.classifySpecial("sonorous_staff", 1.0f);
        assertNotNull(staff);
        assertEquals(20, skill(staff, "magic").Level);
        assertEquals(14, skill(staff, "intelligence").Level);

        for (String nonGear : List.of("resonarium_plate", "warden_carapace", "warden_upgrade_smithing_template")) {
            List<LockItem.Skill> skipped = DeeperDarkerLockRules.classifySpecial(nonGear, 1.0f);
            assertTrue(skipped != null && skipped.isEmpty(), nonGear + " must remain unlocked");
        }
        for (String nonGearPath : List.of("bloom_berries", "sculk_bone", "reinforced_echo_shard")) {
            assertNull(DeeperDarkerLockRules.classifySpecial(nonGearPath, 1.0f));
            assertTrue(LockGen.classifyGear(nonGearPath, DeeperDarkerLockRules.tierBaseForPath(nonGearPath), 1.0f).isEmpty(),
                    nonGearPath + " must remain unlocked");
        }
    }

    @Test
    void iceAndFireAndEpicKnightsAddonFamilyTiersOrderCorrectly() {
        assertEquals(28, DeeperDarkerLockRules.iceFireFamilyBase("dragonsteel_fire_claymore"));
        assertEquals(22, DeeperDarkerLockRules.iceFireFamilyBase("dragon_fire_ahlspiess"));
        assertEquals(22, DeeperDarkerLockRules.iceFireFamilyBase("dragon_ice_estoc"));
        assertEquals(22, DeeperDarkerLockRules.iceFireFamilyBase("dragon_lightning_bastardsword"));
        assertEquals(22, DeeperDarkerLockRules.iceFireFamilyBase("dragonbone_sword_fire"));
        assertEquals(16, DeeperDarkerLockRules.iceFireFamilyBase("myrmex_desert_sword_venom"));
        assertEquals(14, DeeperDarkerLockRules.iceFireFamilyBase("myrmex_jungle_halberd"));
        assertEquals(20, DeeperDarkerLockRules.iceFireFamilyBase("dragon_chivalrylance"));
    }
}
