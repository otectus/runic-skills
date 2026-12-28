package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.registry.availability.FeatureRule.Probe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.otectus.runicskills.registry.availability.Integration.*;

/**
 * The dependency manifest: every built-in perk, passive and Power that has ever depended on another
 * mod, what it needs, and what it does without it.
 *
 * <p>This is the only place a dependency is declared. Registration no longer asks which mods are
 * installed: every feature is always registered, so its id always resolves, saves keep their data
 * and the reason a feature is missing can be stated. {@link Availability} evaluates these rules for
 * the UI, the packets, the commands, the budgets and the effects alike.
 *
 * <p>A feature that is not listed needs nothing but Runic Skills. A feature listed as
 * {@link #standalone} once required a mod its effect never used; it is listed so the decision and
 * its reason stay visible. {@code docs/FEATURE_AVAILABILITY.md} is generated from this table and a
 * unit test fails when the two differ.
 */
public final class FeatureManifest {

    private static final Map<FeatureKind, Map<String, FeatureRule>> RULES = new EnumMap<>(FeatureKind.class);

    private static final String TINKERS = "Acts on a Tinkers' tool, station or melter through a hook that is verified per Tinkers' version.";
    private static final String TINKERS_ADDON = "Acts on content of a Tinkers' add-on, so it needs Tinkers', the add-on and the hook between them.";
    private static final String IMMERSIVE = "Changes a crafting performance at an Immersive station. Vanilla crafting has no performance to change.";
    private static final String VERIFIED_BUILD = "Uses native hooks that are verified against one exact build of the mod.";

    static {
        for (FeatureKind kind : FeatureKind.values()) RULES.put(kind, new LinkedHashMap<>());
        perks();
        passives();
        powers();
    }

    private FeatureManifest() {
    }

    // -- Perks --------------------------------------------------------------------------------

    private static void perks() {
        perks(needs(IRONS_SPELLBOOKS),
                "Acts on Iron's mana, casts, spell schools or summons. Vanilla has no such system to act on.",
                "mana_efficiency", "spell_echo", "arcane_shield", "wellspring", "quickening", "reservoir", "tempo",
                "arcane_recovery", "focus", "mana_bulwark", "arcane_reprieve", "mana_surge", "spellweaver",
                "resonant_casting", "imbued_focus", "quickcast", "long_channel", "continuous_flow",
                "charge_mastery", "fire_mancer", "fire_warded", "fire_catalyst", "ice_mancer", "ice_warded",
                "ice_catalyst", "lightning_mancer", "lightning_warded", "lightning_catalyst", "holy_mancer",
                "holy_warded", "holy_catalyst", "ender_mancer", "ender_warded", "ender_catalyst", "blood_mancer",
                "blood_warded", "blood_catalyst", "evocation_mancer", "evocation_warded", "evocation_catalyst",
                "nature_mancer", "nature_warded", "nature_catalyst", "eldritch_mancer", "eldritch_warded",
                "eldritch_catalyst", "lord_of_the_dead", "life_leech_bound", "spellcraft_knowledge",
                "arcane_linguist", "mana_regeneration", "spell_quickening", "eldritch_power");
        perks(needs(APOTHEOSIS),
                "Reads affixes, sockets, gems or salvaging, which exist only in Apotheosis.",
                "socket_virtuoso", "affix_affinity", "apothic_apprentice", "gem_threaded_armor", "runic_salvager",
                "gem_attunement", "arcane_reforging", "apotheosis_wisdom", "apotheosis_gems", "modular_equipment");
        perks(needs(APOTHEOSIS, APOTHIC_ATTRIBUTES),
                "Raises an attribute that Apothic Attributes registers and implements.",
                "apothic_critical_mastery", "vampiric_fangs", "reapers_edge", "evasive", "arrow_mastery",
                "earthbreaker", "apothic_scholar", "spectral_ward", "ghostbound", "heart_of_the_healer");
        perks(needs(IRONS_SPELLBOOKS, APOTHEOSIS),
                "Joins Iron's casting to Apotheosis affixes or sockets; it needs both sides.",
                "spellsocket", "resonant_affixes", "affix_focus");
        perks(needs(ARS_NOUVEAU),
                "Acts on Ars glyphs, Source, mana or familiars, which vanilla does not have.",
                "ars_form_projectile", "ars_form_touch", "ars_form_self", "ars_wild_manipulation",
                "ars_hedgewitch", "ars_emberforged", "ars_stormcaller", "ars_geomancer", "ars_conjurer",
                "ars_abjurer", "ars_arcane_weaver", "arcane_efficiency", "glyph_mastery", "arcane_ward",
                "spell_shield", "arcane_scholar", "familiar_bond", "golem_commander", "ward_master", "ars_savant",
                "source_well", "source_attunement");
        perks(needs(IRONS_SPELLBOOKS, ARS_NOUVEAU),
                "Carries a school bonus from one spell system to the other; it needs both.",
                "schoolbridge_fire", "schoolbridge_water", "schoolbridge_air", "schoolbridge_earth",
                "schoolbridge_abjuration", "schoolbridge_manipulation", "unified_arcana");
        perks(needs(IRONS_SPELLBOOKS, ARS_NOUVEAU, APOTHEOSIS),
                "Rewards combining all three systems.",
                "triple_threat");
        perks(needsAny(ICE_AND_FIRE, SAINTS_DRAGONS),
                "Harmonized across Ice and Fire and Saint's Dragons (dragons, elemental attacks, dragon weapons, hearts and hatchlings).",
                "dragon_slayer", "mythic_fortitude", "draconic_fury", "dragon_heart", "dragon_lore", "beast_tamer");
        perks(needs(ICE_AND_FIRE),
                "Acts on Ice and Fire dragon bone, scale, dragonsteel or magical dragon items.",
                "dragon_bone_mastery", "dragon_scale_armor", "dragonhide", "dragon_magic");
        perks(needs(ICE_AND_FIRE).probe(Probe.ITEM_PREFIX, "iceandfire:myrmex_"),
                "Needs myrmex armor to wear. Ice and Fire: Community Edition uses the same mod id and has none.",
                "myrmex_carapace");
        perks(needs(CATACLYSM),
                "Acts on Cataclysm's damage or weapons.",
                "cataclysm_resistance", "cataclysms_wrath");
        perks(needs(MOWZIES_MOBS),
                "Acts on Mowzie's bosses or weapon abilities. Siege Breaker covers vanilla bosses.",
                "boss_hunter", "mowzies_might");
        perks(needs(CULINARY),
                "Would repeat another perk without a culinary mod: Hearty Feast already lengthens vanilla food effects and Nourishing Meal already adds saturation.",
                "master_chef", "culinary_expert");
        perks(needs(OVERGEARED),
                "Changes an Overgeared forging result.",
                "steady_hammer", "blueprint_savant", "metallurgist", "master_smith");
        perks(needs(SAMURAI_DYNASTY),
                "Needs Samurai Dynasty's katanas or ninja armor.",
                "samurais_edge", "ninja_training");
        perks(needs(SPARTAN_WEAPONRY),
                "Needs Spartan's polearms or other weapons.",
                "polearm_mastery", "spartans_discipline", "spartan_marksmanship");
        perks(needs(NICHIRIN_DYNASTY),
                "Needs a nichirin katana.",
                "nichirin_blade");
        perks(needs(FANTASY_ARMOR),
                "Needs a Fantasy Armor piece to wear.",
                "fantasy_fortitude");
        perks(needs(LOCKS),
                "Acts on keys, locks or lock picks.",
                "key_forge", "lock_expert", "safe_builder");
        perks(needs(SIEGE_MACHINES),
                "Raises the damage of siege machines.",
                "siege_engineer");
        perks(needs(MINECOLONIES),
                "Protects colony buildings.",
                "heritage_builder");
        perks(needsAny(BETTER_COMBAT, EPIC_FIGHT),
                "Vanilla has no two-handed weapons, so there is no grip rule to lift. The Spartan Weaponry port declares its two-handed weapons through Better Combat.",
                "titans_grip");

        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "CLASSIFICATION"), TINKERS,
                "tc_adaptive_grip", "tc_counterweight", "tc_plate_discipline", "tc_precision_footing",
                "tc_tempered_edge");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "WORKSHOP"), TINKERS,
                "tc_cast_keeper", "tc_ember_guard", "tc_thermal_rhythm", "tc_workshop_cadence");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "REPAIR"), TINKERS,
                "tc_field_service");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "KEYSTONE"), TINKERS,
                "tc_keystone_tinker");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "STATION_TRANSACTIONS"), TINKERS,
                "tc_material_harmony");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "PROJECTILES"), TINKERS,
                "tc_measured_draw", "tc_returning_hand");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "STATION_TRANSACTIONS,WEAR_AVOIDANCE"), TINKERS,
                "tc_repair_memory");
        perks(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "WEAR_AVOIDANCE"), TINKERS,
                "tc_slime_steward");
        perks(needs(TCONSTRUCT, TC_INTEGRATIONS).probe(Probe.TCONSTRUCT, "ADDON_BOTANIA_REPAIR_CHARGE"), TINKERS_ADDON,
                "tc_mana_polisher");
        perks(needs(TCONSTRUCT, TC_INTEGRATIONS).probe(Probe.TCONSTRUCT, "ADDON_ARS_ARMOR_REPAIR"), TINKERS_ADDON,
                "tc_source_tempering");
        perks(needs(TCONSTRUCT, TC_INTEGRATIONS).probe(Probe.TCONSTRUCT, "ADDON_OFFHAND_MELEE"), TINKERS_ADDON,
                "tc_clockwork_alternation");
        perks(needs(TCONSTRUCT, TC_INTEGRATIONS).probe(Probe.TCONSTRUCT, "ADDON_SOUL_STAINED"), TINKERS_ADDON,
                "tc_soulsteel_resolve");
        perks(needs(TCONSTRUCT, TC_LEVELLING).probe(Probe.TCONSTRUCT, "ADDON_TOOL_LEVELLING"), TINKERS_ADDON,
                "tc_seasoned_hands");
        perks(needs(TCONSTRUCT, TC_DELIGHT).probe(Probe.TCONSTRUCT, "ADDON_CULINARY_EFFECT"), TINKERS_ADDON,
                "tc_banquet_of_cinders");
        perks(needs(TCONSTRUCT, TC_ADVANCED).probe(Probe.TCONSTRUCT, "ADDON_TOOL_ENERGY"), TINKERS_ADDON,
                "tc_charged_craft");
        perks(needs(TCONSTRUCT, TC_THINKING).probe(Probe.TCONSTRUCT, "ADDON_THINKING_DEATH_TRIGGER"), TINKERS_ADDON,
                "tc_thinking_last_thought");
        perks(needs(TCONSTRUCT, TC_THINKING).probe(Probe.TCONSTRUCT, "ADDON_THINKING_XP_TRIGGER"), TINKERS_ADDON,
                "tc_thinking_studied_recall");
        perks(needs(TCONSTRUCT, TC_THINKING).probe(Probe.TCONSTRUCT, "ADDON_THINKING_EMBELLISHMENT"), TINKERS_ADDON,
                "tc_thinking_embellished_focus");
        perks(needs(TCONSTRUCT, TC_JEWELRY).probe(Probe.TCONSTRUCT, "ADDON_JEWELRY_MATERIAL"), TINKERS_ADDON,
                "tc_jeweler_setting");
        perks(needs(TCONSTRUCT, TC_JEWELRY).probe(Probe.TCONSTRUCT, "ADDON_JEWELRY_GEM_ATTRIBUTES"), TINKERS_ADDON,
                "tc_gem_attunement");
        perks(needs(TCONSTRUCT, TC_JEWELRY).probe(Probe.TCONSTRUCT, "ADDON_JEWELRY_UNDYING"), TINKERS_ADDON,
                "tc_undying_lustre");
        perks(needs(TCONSTRUCT, TC_JEWELRY).probe(Probe.TCONSTRUCT, "ADDON_JEWELRY_POLISH"), TINKERS_ADDON,
                "tc_polished_facet");
        perks(needs(IMMERSIVE_SMITHING).probe(Probe.IMMERSIVE), IMMERSIVE,
                "ims_true_temper", "ims_keen_edge", "ims_second_heat", "ims_frugal_smith", "ims_patient_grinder",
                "ims_steady_hammer");
        perks(needs(IMMERSIVE_TANNING).probe(Probe.IMMERSIVE), IMMERSIVE,
                "imt_clean_flesh", "imt_tight_stitch", "imt_thrifty_cutter", "imt_sure_hand");
        perks(needs(IMMERSIVE_ENCHANTING).probe(Probe.IMMERSIVE), IMMERSIVE,
                "ime_attuned_hands", "ime_steadfast_binding", "ime_thrifty_ritual");
        perks(needs(IMMERSIVE_JEWELRY).probe(Probe.IMMERSIVE), IMMERSIVE,
                "imj_steady_setting", "imj_flawless_prong", "imj_gem_saver", "imj_lapidarys_eye",
                "imj_careful_facets");
        perks(needs(IMMERSIVE_APOTHEOSIS).probe(Probe.IMMERSIVE), IMMERSIVE,
                "ima_practiced_hands");
        perks(needs(SIMPLY_SWORDS).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "ss_awake_and_ready", "ss_gemguard", "ss_measured_steel", "ss_patient_temper", "ss_relic_care",
                "ss_resonant_reading", "ss_returning_grip", "ss_spellsteel_discipline");
        perks(needs(SIMPLY_MORE).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "sm_breach_reader", "sm_couched_discipline", "sm_countergrip", "sm_long_measure",
                "sm_many_forms_one_hand", "sm_measured_blows", "sm_relic_care", "sm_saddleward");
        perks(needs(TRAVELOPTICS).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "tom_aqua_attunement", "tom_artificers_poise", "tom_bound_companion", "tom_changing_tides",
                "tom_measured_current", "tom_pressure_reader", "tom_relic_discipline", "tom_talent_composure");
        perks(needs(TIDE).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "tide_baitkeeper", "tide_careful_landing", "tide_field_naturalist", "tide_many_waters",
                "tide_measured_cast", "tide_patient_hands", "tide_read_the_water", "tide_sure_line");
        perks(needs(PARCOOL).probe(Probe.PARCOOL_ACTION),
                "Unlocks one ParCool action; the action itself is ParCool's.",
                "parcool_crawl", "parcool_hide_in_block", "parcool_charge_jump", "parcool_slide",
                "parcool_hang_on", "parcool_slide_down", "parcool_hang_down", "parcool_climb_up",
                "parcool_pole_climb", "parcool_fast_run", "parcool_fast_swim", "parcool_trick_jump",
                "parcool_vault", "parcool_dive", "parcool_wall_jump", "parcool_long_jump", "parcool_breakfall",
                "parcool_skydive", "parcool_dodge", "parcool_wall_run", "parcool_horizontal_wall_run",
                "parcool_castaway");

        perks(needsAny(IRONS_SPELLBOOKS, ARS_NOUVEAU),
                "Vanilla gives a player almost no elemental damage of their own to raise.",
                "elemental_master");

        // -- Fallbacks: the same role, carried by vanilla mechanics --
        perks(needsAny(IRONS_SPELLBOOKS, ARS_NOUVEAU).orFallback(),
                "Vanilla's own offensive magic is the thrown potion of Harming, so the perk raises that.",
                "spell_amplifier");
        perks(needsAny(IRONS_SPELLBOOKS, ARS_NOUVEAU).orFallback(),
                "Witches, evokers and guardians attack with magic in vanilla, so there is still something to dodge.",
                "spell_dodge");
        perks(needsAny(SPARTAN_WEAPONRY, BETTER_COMBAT, EPIC_FIGHT).orFallback(),
                "The axe is vanilla's heavy weapon. With a weapon mod the perk covers every two-handed weapon as well.",
                "brutal_swing");
        perks(needs(CULINARY).orFallback(),
                "Vanilla has cooked meals too: the stews, soups and pie in runicskills:standalone_meals.",
                "nourishing_meal", "comfort_food");
        perks(needs(STARCATCHER).orFallback(),
                "Vanilla fishing has the same moments: a catch, the first one of a day, and a treasure table.",
                "catch_of_the_day", "anglers_insight", "angler_luck");

        // -- Standalone: these were tied to a mod their effect never used --
        perks(standalone(), "Was tied to L_Ender's Cataclysm. It works on every boss, the vanilla ones included.",
                "siege_breaker", "cataclysm_spoils");
        perks(standalone(), "Was tied to Ice and Fire. It uses vanilla damage, mounts and End treasure only.",
                "mythical_berserker", "draconic_constitution", "dragon_rider", "dragon_hoard");
        perks(standalone(), "Was tied to Saint's Dragons. The Ender Dragon breathes too.", "dragon_breath_shield");
        perks(standalone(), "Was tied to Samurai Dynasty. It reacts to any hit taken.", "samurai_resolve");
        perks(standalone(), "Was tied to a culinary mod. It works on vanilla crops and food.",
                "farmers_hand", "hearty_feast", "fortune_cookie");
        perks(standalone(), "Was tied to Iron's Spells. It costs experience points, or strikes with vanilla lightning.",
                "mana_shield", "chain_lightning_strike");
        perks(standalone(), "Was tied to Ars Nouveau. It covers wolves, golems and every other owned creature.", "summoner");
        perks(standalone(), "Was tied to Stalwart Dungeons. It checks the runicskills:dungeons structure tag, which lists vanilla dungeons.",
                "stalwart_striker", "explorers_vigor", "dungeon_resilience", "adventurers_luck");

        // -- Content and ownership --
        perks(standalone().probe(Probe.RUNIC_ITEMS),
                "Acts on runic gear. Runic Skills adds none, so another mod or datapack has to.",
                "runic_might", "runecrafter", "runic_enchantment", "rune_mastery", "runic_engineering");
        perks(standalone().probe(Probe.STACK_OWNERSHIP),
                "Raises backpack stack sizes, unless a stack-size mod already owns them.", "pack_mule");
        perks(standalone().probe(Probe.ENCHANTMENT_HIDING),
                "Reveals enchantment names, so there must be something hiding them.", "scholar");
    }

    // -- Passives -----------------------------------------------------------------------------

    private static void passives() {
        passives(needs(IRONS_SPELLBOOKS), "Raises an attribute that Iron's Spells registers and reads.",
                "spell_power", "max_mana", "cast_time_reduction");
        passives(needs(ARS_NOUVEAU), "Raises an attribute that Ars Nouveau registers and reads.",
                "ars_spell_damage", "ars_flat_mana", "ars_warding");
        passives(needs(APOTHIC_ATTRIBUTES), "Raises an attribute that Apothic Attributes registers and implements.",
                "life_steal", "healing_received", "draw_speed", "dodge_chance", "experience_gained", "mining_speed",
                "cold_damage", "crit_chance", "fire_damage", "arrow_velocity", "armor_pierce");
        passives(needs(PARCOOL).probe(Probe.PARCOOL_STAMINA),
                "Raises ParCool's stamina, unless Epic Fight or another mod owns stamina.",
                "parcool_max_stamina", "parcool_stamina_recovery");
        passives(needs(PARCOOL).probe(Probe.PARCOOL_ACTION), "Raises an attribute that only ParCool 4 registers.",
                "parcool_fast_run_speed");
    }

    // -- Powers -------------------------------------------------------------------------------

    private static void powers() {
        powers(needs(IRONS_SPELLBOOKS), "Changes a spell, school or summon of Iron's Spells.",
                "ember_trail", "kindle", "heat_haze", "scorched_earth", "pyroclasm", "brittle", "frost_echo",
                "shatter", "reforge_the_shadow", "glacial_sovereign", "static_cling", "crackle_arc", "skybreaker",
                "conduit_mark", "thunder_lord", "sanctified_strike", "fortifying_bond", "guided_fate",
                "wings_of_judgment", "herald_of_dawn", "step_between", "arcane_echo", "counterspell_riposte",
                "black_hole_resonance", "unraveled", "fang_follow_through", "vex_taunt", "creeper_cascade_mastery",
                "shield_wall", "tricksters_aria", "poisoners_thumb", "rooted", "blight_spread", "venomous_harvest",
                "the_grove_remembers", "crimson_tithe", "marrow_sense", "sacrifice_cascade", "harvest_the_weak",
                "the_hearts_toll", "forbidden_knowledge", "blind_witness", "kinetic_affinity", "piercing_insight",
                "the_apocrypha_awakens");
        powers(needs(IRONS_SPELLBOOKS), "Acts on an Iron's cooldown, mana bar or channelled cast; vanilla has none of them.",
                "the_long_note", "warmages_covenant", "the_still_mind", "lingering_grace", "arcane_riposte");
        powers(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "CLASSIFICATION"), TINKERS,
                "tc_first_heat", "tc_plumb_line", "tc_hammer_and_tongs");
        powers(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "STATION_TRANSACTIONS"), TINKERS,
                "tc_quench", "tc_working_memory", "tc_great_work");
        powers(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "WEAR_AVOIDANCE"), TINKERS,
                "tc_temper_reserve", "tc_last_temper");
        powers(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "PROJECTILES"), TINKERS,
                "tc_resonant_return");
        powers(needs(TCONSTRUCT).probe(Probe.TCONSTRUCT, "WORKSHOP"), TINKERS,
                "tc_workshop_aegis", "tc_foundry_heart", "tc_many_hands");
        powers(needs(IMMERSIVE_SMITHING).probe(Probe.IMMERSIVE), IMMERSIVE, "ims_quenching_breath");
        powers(needs(IMMERSIVE_TANNING).probe(Probe.IMMERSIVE), IMMERSIVE, "imt_tanners_rhythm");
        powers(needs(IMMERSIVE_ENCHANTING).probe(Probe.IMMERSIVE), IMMERSIVE, "ime_runebinders_focus");
        powers(needs(IMMERSIVE_JEWELRY).probe(Probe.IMMERSIVE), IMMERSIVE, "imj_lapidary_trance");
        powers(needs(SIMPLY_SWORDS).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "ss_awakened_arsenal", "ss_mark_of_the_draw", "ss_resonant_breath", "ss_returning_steel",
                "ss_seal_of_gemguard", "ss_seal_of_the_interval");
        powers(needs(SIMPLY_MORE).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "sm_broken_guard", "sm_changing_arsenal", "sm_first_pass", "sm_hold_the_breach",
                "sm_measured_reach", "sm_reversal");
        powers(needs(TRAVELOPTICS).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "tom_artificers_accord", "tom_companions_wake", "tom_confluence", "tom_sheltering_current",
                "tom_stillwater", "tom_undertow");
        powers(needs(TIDE).probe(Probe.EVIDENCE), VERIFIED_BUILD,
                "tide_anglers_almanac", "tide_between_ember_and_star", "tide_favor_from_the_deep",
                "tide_keeper_of_the_banks", "tide_stillwater_oath", "tide_unbroken_thread");

        powers(needs(IRONS_SPELLBOOKS).orFallback(),
                "Iron's teleports cost half the mana; without Iron's, a second ender pearl thrown in quick succession is returned.",
                "folded_space");
    }

    // -- Lookup -------------------------------------------------------------------------------

    /** The rule for a built-in feature, or {@code null} when it depends on nothing. */
    @Nullable
    public static FeatureRule rule(FeatureKind kind, String id) {
        return RULES.get(kind).get(id);
    }

    public static Collection<FeatureRule> rules(FeatureKind kind) {
        return Collections.unmodifiableCollection(RULES.get(kind).values());
    }

    // -- Declaration helpers --------------------------------------------------------------------

    /** The requirement part of a rule, before it is given to its features. */
    private record Needs(List<Integration> allOf, List<Integration> anyOf, Probe probe, String capability,
                         boolean fallback) {
        Needs probe(Probe next) {
            return probe(next, "");
        }

        Needs probe(Probe next, String argument) {
            return new Needs(allOf, anyOf, next, argument, fallback);
        }

        Needs orFallback() {
            return new Needs(allOf, anyOf, probe, capability, true);
        }
    }

    private static Needs needs(Integration... all) {
        return new Needs(List.of(all), List.of(), Probe.NONE, "", false);
    }

    private static Needs needsAny(Integration... any) {
        return new Needs(List.of(), List.of(any), Probe.NONE, "", false);
    }

    private static Needs standalone() {
        return needs();
    }

    private static void perks(Needs needs, String note, String... ids) {
        add(FeatureKind.PERK, needs, note, ids);
    }

    private static void passives(Needs needs, String note, String... ids) {
        add(FeatureKind.PASSIVE, needs, note, ids);
    }

    private static void powers(Needs needs, String note, String... ids) {
        add(FeatureKind.POWER, needs, note, ids);
    }

    private static void add(FeatureKind kind, Needs needs, String note, String... ids) {
        for (String id : ids) {
            FeatureRule previous = RULES.get(kind).put(id, new FeatureRule(kind, id, needs.allOf(), needs.anyOf(),
                    needs.probe(), needs.capability(), needs.fallback(), note));
            if (previous != null) throw new IllegalStateException("Duplicate rule for " + kind.id() + " " + id);
        }
    }

    /** Every rule of every kind, in declaration order. */
    public static List<FeatureRule> all() {
        List<FeatureRule> all = new ArrayList<>();
        for (FeatureKind kind : FeatureKind.values()) all.addAll(RULES.get(kind).values());
        return List.copyOf(all);
    }
}
