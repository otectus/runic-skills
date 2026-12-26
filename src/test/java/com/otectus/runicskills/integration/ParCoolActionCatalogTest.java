package com.otectus.runicskills.integration;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the pure NeoForge-free {@link ParCoolSkillTreeModel} matches ParCool 4.x's
 * {@code crawl}, {@code hang}, and {@code runs} skill trees 1-to-1.
 */
class ParCoolActionCatalogTest {

    @Test
    void catalogCoversAllTwentyTwoLearnableActionsUniquely() {
        List<ParCoolSkillTreeModel.Node> all = ParCoolSkillTreeModel.all();
        assertEquals(22, all.size(), "ParCool 4.x has 22 learnable actions across crawl/hang/runs");

        Set<String> actionPaths = new HashSet<>();
        Set<String> perkIds = new HashSet<>();
        for (ParCoolSkillTreeModel.Node node : all) {
            assertTrue(actionPaths.add(node.actionPath()), "Duplicate action path: " + node.actionPath());
            assertTrue(perkIds.add(node.perkId()), "Duplicate perk id: " + node.perkId());
            assertTrue(ParCoolSkillTreeModel.isParCoolPerk(node.perkId()));
            assertTrue(node.defaultRequiredLevel() > 0 && node.defaultRequiredLevel() <= 32);
            if (node.parentPerkId() != null) {
                assertNotNull(ParCoolSkillTreeModel.byPerkId(node.parentPerkId()),
                        "Missing parent perk id " + node.parentPerkId() + " for " + node.perkId());
            }
        }
    }

    @Test
    void parentRelationshipsMatchParCoolSkillTrees() {
        // Crawl tree (4)
        assertNull(ParCoolSkillTreeModel.parentPerkId("parcool_crawl"));
        assertEquals("parcool_crawl", ParCoolSkillTreeModel.parentPerkId("parcool_hide_in_block"));
        assertEquals("parcool_crawl", ParCoolSkillTreeModel.parentPerkId("parcool_charge_jump"));
        assertEquals("parcool_crawl", ParCoolSkillTreeModel.parentPerkId("parcool_slide"));

        // Hang tree (5)
        assertNull(ParCoolSkillTreeModel.parentPerkId("parcool_hang_on"));
        assertEquals("parcool_hang_on", ParCoolSkillTreeModel.parentPerkId("parcool_slide_down"));
        assertEquals("parcool_hang_on", ParCoolSkillTreeModel.parentPerkId("parcool_hang_down"));
        assertEquals("parcool_hang_on", ParCoolSkillTreeModel.parentPerkId("parcool_climb_up"));
        assertEquals("parcool_climb_up", ParCoolSkillTreeModel.parentPerkId("parcool_pole_climb"));

        // Runs tree (13)
        assertNull(ParCoolSkillTreeModel.parentPerkId("parcool_fast_run"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_fast_swim"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_trick_jump"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_vault"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_dive"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_wall_jump"));
        assertEquals("parcool_fast_run", ParCoolSkillTreeModel.parentPerkId("parcool_horizontal_wall_run"));
        assertEquals("parcool_trick_jump", ParCoolSkillTreeModel.parentPerkId("parcool_long_jump"));
        assertEquals("parcool_trick_jump", ParCoolSkillTreeModel.parentPerkId("parcool_dodge"));
        assertEquals("parcool_vault", ParCoolSkillTreeModel.parentPerkId("parcool_breakfall"));
        assertEquals("parcool_dive", ParCoolSkillTreeModel.parentPerkId("parcool_skydive"));
        assertEquals("parcool_wall_jump", ParCoolSkillTreeModel.parentPerkId("parcool_wall_run"));
        assertEquals("parcool_wall_run", ParCoolSkillTreeModel.parentPerkId("parcool_castaway"));
    }

    @Test
    void treeIsAcyclicAndDescendantCascadeIsComplete() {
        for (ParCoolSkillTreeModel.Node node : ParCoolSkillTreeModel.all()) {
            Set<String> seen = new HashSet<>();
            String cur = node.perkId();
            while (cur != null) {
                assertTrue(seen.add(cur), "Cycle detected at " + cur);
                cur = ParCoolSkillTreeModel.parentPerkId(cur);
            }
        }

        assertEquals(Set.of("parcool_hide_in_block", "parcool_charge_jump", "parcool_slide"),
                Set.copyOf(ParCoolSkillTreeModel.descendantPerkIds("parcool_crawl")));

        assertEquals(Set.of("parcool_wall_run", "parcool_castaway"),
                Set.copyOf(ParCoolSkillTreeModel.descendantPerkIds("parcool_wall_jump")));

        List<String> fastRunDescendants = ParCoolSkillTreeModel.descendantPerkIds("parcool_fast_run");
        assertEquals(12, fastRunDescendants.size());
        assertTrue(fastRunDescendants.contains("parcool_castaway"));
        assertTrue(fastRunDescendants.contains("parcool_breakfall"));
        assertTrue(fastRunDescendants.contains("parcool_skydive"));
        assertTrue(fastRunDescendants.contains("parcool_dodge"));
    }

    @Test
    void prerequisiteEvaluationRespectsAncestorsAndToggle() {
        Set<String> active = new HashSet<>();
        assertNull(ParCoolSkillTreeModel.missingPrerequisitePerkId(active::contains, "parcool_fast_run"));
        assertEquals("parcool_wall_run",
                ParCoolSkillTreeModel.missingPrerequisitePerkId(active::contains, "parcool_castaway"));

        active.add("parcool_wall_run");
        assertEquals("parcool_wall_jump",
                ParCoolSkillTreeModel.missingPrerequisitePerkId(active::contains, "parcool_castaway"));

        active.add("parcool_castaway");
        // Missing ancestor still blocks chain when enforcePrerequisites = true
        assertFalse(ParCoolSkillTreeModel.isNodeChainActive(active::contains, "parcool_castaway", true));
        // Allowed when enforcePrerequisites = false
        assertTrue(ParCoolSkillTreeModel.isNodeChainActive(active::contains, "parcool_castaway", false));

        active.add("parcool_wall_jump");
        active.add("parcool_fast_run");
        assertNull(ParCoolSkillTreeModel.missingPrerequisitePerkId(active::contains, "parcool_castaway"));
        assertTrue(ParCoolSkillTreeModel.isNodeChainActive(active::contains, "parcool_castaway", true));
    }

    @Test
    void passiveIdsAreTracked() {
        assertEquals(3, ParCoolSkillTreeModel.PASSIVE_IDS.size());
        assertTrue(ParCoolSkillTreeModel.isParCoolPassive("parcool_max_stamina"));
        assertTrue(ParCoolSkillTreeModel.isParCoolPassive("parcool_stamina_recovery"));
        assertTrue(ParCoolSkillTreeModel.isParCoolPassive("parcool_fast_run_speed"));
        assertFalse(ParCoolSkillTreeModel.isParCoolPassive("parcool_crawl"));

        assertTrue(ParCoolSkillTreeModel.isParCoolStaminaPassive("parcool_max_stamina"));
        assertTrue(ParCoolSkillTreeModel.isParCoolStaminaPassive("parcool_stamina_recovery"));
        assertFalse(ParCoolSkillTreeModel.isParCoolStaminaPassive("parcool_fast_run_speed"));
    }

    @Test
    void v3ActionMappingCoversTwentyOnePerksAndLeavesOnlyCastawayAndFastRunSpeedDormant() {
        assertEquals(Set.of("parcool_castaway"), ParCoolSkillTreeModel.V3_UNAVAILABLE_PERK_IDS);
        assertEquals(Set.of("parcool_fast_run_speed"), ParCoolSkillTreeModel.V3_UNAVAILABLE_PASSIVE_IDS);

        Set<String> mappedPerkIds = new HashSet<>(ParCoolSkillTreeModel.V3_ACTION_CLASS_TO_PERK_ID.values());
        assertEquals(21, mappedPerkIds.size(), "21 of 22 ParCool perks map to verified 3.4.3.3 actions");
        assertFalse(mappedPerkIds.contains("parcool_castaway"));
        for (ParCoolSkillTreeModel.Node node : ParCoolSkillTreeModel.all()) {
            if ("parcool_castaway".equals(node.perkId())) {
                assertFalse(ParCoolSkillTreeModel.isV3PerkSupported(node.perkId()));
            } else {
                assertTrue(ParCoolSkillTreeModel.isV3PerkSupported(node.perkId()),
                        "Expected v3 support for " + node.perkId());
                assertTrue(mappedPerkIds.contains(node.perkId()),
                        "Missing v3 action mapping for " + node.perkId());
            }
        }
        assertEquals("parcool_hang_down", ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("HangDown"));
        assertEquals("parcool_hang_down", ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("JumpFromBar"));
        assertEquals("parcool_trick_jump", ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("Flipping"));
        assertEquals("parcool_breakfall", ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("Tap"));
        assertEquals("parcool_breakfall", ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("BreakfallReady"));
        assertNull(ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName("RideZipline"));
    }
}
