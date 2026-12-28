package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.config.models.LockItem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keyword classification for discovered (registry-scanned) item locks — pure logic, no registry.
 *
 * <p>{@link LockGen} runs across <em>every</em> item of a namespace it has never seen, so a keyword
 * that also occurs inside an unrelated word gates that item too, silently, in whichever of the
 * discovered mods happens to name something that way. The matcher used to be a bare
 * {@code String#contains}: {@code bow} claimed {@code bowl} and {@code rainbow}, {@code axe}
 * claimed every {@code waxed_*}, {@code cap} claimed {@code mushroom_cap} (RS-049). These are the
 * regression cases for the word-boundary matcher and the never-gear list that replaced it.
 */
class LockGenTest {

    private static List<LockItem.Skill> classify(String path) {
        return LockGen.classifyGear(path, 10, 1.0f);
    }

    private static boolean locked(String path) {
        return !classify(path).isEmpty();
    }

    private static LockItem.Skill skill(List<LockItem.Skill> skills, String name) {
        return skills.stream().filter(s -> name.equalsIgnoreCase(s.Skill.toString())).findFirst().orElse(null);
    }

    @Test
    void keywordsInsideUnrelatedWordsDoNotLock() {
        // "bow" inside bowl/rainbow, "axe" inside waxed, "cap" inside a mushroom cap,
        // "orb" inside orbit, "club" inside a sandwich. Every one of these was gear before.
        for (String path : List.of(
                "bowl", "rainbow_wool", "waxed_copper_block", "waxed_cut_copper_stairs",
                "orbital_beacon", "scrollwork_block", "bowline_rope")) {
            assertFalse(locked(path), path + " must not be classified as gear");
        }
    }

    @Test
    void vanillaStyleRodsAreNeverMagicImplements() {
        // "rod" is a real magic-implement keyword, and also names four vanilla non-gear items.
        // Segment matching alone cannot separate them: fishing_rod's last segment IS "rod".
        // "cap" is genuinely a helmet keyword and genuinely the top of a mushroom; a whole-segment
        // match cannot tell them apart, so the collision is listed rather than guessed at.
        for (String path : List.of("fishing_rod", "lightning_rod", "blaze_rod", "end_rod",
                "iron_fishing_rod", "diamond_fishing_rod", "brown_mushroom_cap")) {
            assertFalse(locked(path), path + " must not be classified as gear");
            assertTrue(LockGen.isNeverGear(path), path + " must be on the never-gear list");
        }
    }

    @Test
    void genuineGearStillClassifies() {
        assertEquals("strength", skill(classify("iron_sword"), "strength").Skill.toString().toLowerCase());
        assertTrue(locked("steel_greatsword"));
        assertTrue(locked("dwarven_battleaxe"));
        assertTrue(locked("diamond_pickaxe"));
        assertTrue(locked("oak_crossbow"));
        assertTrue(locked("netherite_helmet"));
        assertTrue(locked("plate_armor"));
        assertTrue(locked("tower_shield"));
        assertTrue(locked("arcane_rod"));
        assertTrue(locked("elder_spell_book"));
    }

    @Test
    void categorySplitIsUnchanged() {
        // Order of evaluation still matters: pickaxe is a tool, a bare axe is a weapon,
        // and a quarterstaff is melee rather than a magic implement.
        assertEquals(10, skill(classify("iron_pickaxe"), "building").Level);
        assertEquals(10, skill(classify("iron_axe"), "strength").Level);
        assertEquals(10, skill(classify("oak_quarterstaff"), "strength").Level);
        assertEquals(10, skill(classify("apprentice_staff"), "magic").Level);
        assertEquals(10, skill(classify("iron_helmet"), "endurance").Level);
        assertEquals(10, skill(classify("yew_longbow"), "dexterity").Level);
    }

    @Test
    void nonGearIsStillLeftAlone() {
        for (String path : List.of("iron_ingot", "bread", "oak_planks", "wheat_seeds", "red_dye")) {
            assertFalse(locked(path), path + " must not be classified as gear");
        }
    }

    @Test
    void ironsBooksLeaveTheKeywordPathEntirely() {
        // 2.2.1: spellbook chassis are resolved by the curated table and the metadata profile, so
        // the Iron's provider must route them away from keyword classification before it runs.
        // These are the paths that used to fall through bookTier() to a flat 8.
        for (String path : List.of("wimpy_spell_book", "ice_spell_book", "dragonskin_spell_book",
                "villager_spell_book", "necronomicon_spell_book", "cursed_doll_spell_book")) {
            assertTrue(IronsSpellbooksLockProvider.isBook(path), path + " must be resolved as a book");
        }
    }

    @Test
    void ironsNonBookGearStaysOnTheKeywordPath() {
        // Staves, scrolls, orbs, jewellery and mage armour carry no capacity metadata to read, so
        // their registry paths remain the only description of them there is.
        for (String path : List.of("wizard_staff", "fire_scroll", "upgrade_orb",
                "wizard_helmet", "affinity_ring")) {
            assertFalse(IronsSpellbooksLockProvider.isBook(path),
                    path + " must not be treated as a spellbook chassis");
        }
        assertTrue(IronsSpellbooksLockProvider.classify("scroll_pouch", 1.0f).isEmpty(),
                "scroll_pouch is a loot container, not a castable scroll");
        assertFalse(IronsSpellbooksLockProvider.classify("fire_scroll", 1.0f).isEmpty(),
                "fire_scroll must remain gated");
        assertFalse(IronsSpellbooksLockProvider.classify("upgrade_orb", 1.0f).isEmpty(),
                "upgrade_orb must remain gated");
    }

    @Test
    void craftingIngredientsTemplatesAndNonGearAreNotLocked() {
        // Pack-wide audit regressions (2.5.4): templates, decorations, mob-drop rods, fragments,
        // bindings, blank scrolls, pouches, guide tomes, spawn eggs, fish buckets, and creative
        // admin utilities must never be classified as equippable/usable gear.
        for (String path : List.of(
                "dragon_armor_template", "netherite_upgrade_template", "hood_decoration",
                "bluff_rod", "spellbook_binding", "blank_scroll", "dummy_scroll_geo",
                "scroll_pouch", "trident_fragment", "knights_sword_blade_half",
                "beetle_armor_piece", "guide_tome", "creative_dragon_gender_wand",
                "creative_spell_book", "pike_bucket", "obsidian_pike_bucket",
                "pike_spawn_egg", "crossbow_pirate_spawn_egg", "dragon_guard_sword_spawn_egg",
                "sword_blueprint", "axe_mold", "helmet_mould", "armor_schematic",
                "sword_hilt", "axe_handle", "spear_shaft", "pickaxe_head", "blade_scrap",
                "armor_repair_kit", "armor_trim_inlay")) {
            assertFalse(locked(path), path + " must not be classified as gear");
            assertTrue(LockGen.isNeverGear(path), path + " must be recognized as non-gear");
        }
    }

    @Test
    void dragonBardingAndGenuineModdedGearRemainLocked() {
        // Real dragon armor/barding, pikes, spellbooks, and scrapping tomes must NOT be un-locked
        // by crafting-ingredient exclusions.
        for (String path : List.of(
                "raevyx_armor_set", "varasuchus_armor_set", "volitans_armor_set",
                "dragonlord_sword", "blood_tempest_katana", "blood_tempest_helmet",
                "steel_pike", "dragonsteel_fire_pike", "ice_pike",
                "energized_core_spellbook", "scrap_tome", "improved_scrap_tome",
                "fire_rod", "divining_rod")) {
            assertTrue(locked(path), path + " is genuine gear and must remain locked");
        }
    }
}
