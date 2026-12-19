package com.otectus.runicskills.registry.powers;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.resources.ResourceLocation;

/**
 * School identifier for a {@link Power}. Two flavors:
 * <ul>
 *   <li>An ISS school (namespace {@code irons_spellbooks}) — Fire, Ice, Lightning, Holy,
 *       Ender, Blood, Evocation, Nature, Eldritch.</li>
 *   <li>A cross-cutting category (namespace {@code runicskills}) — Projectile, Channel,
 *       Summon, Mobility, WeaponCaster, Utility. These don't appear in
 *       {@code SchoolRegistry}; they're our own classification axis from
 *       RUNIC_SKILLS_POWERS.md §5.</li>
 * </ul>
 * Stored as a {@link ResourceLocation} so JSON overrides round-trip cleanly and so
 * Iron's-Botany-style addon schools (e.g. {@code irons_spellbooks:flora}) work with no
 * code changes — see RUNIC_SKILLS_POWERS.md §5 of the magic doc.
 */
public final class PowerSchool {

    private static final String ISS_NS = "irons_spellbooks";

    public static final ResourceLocation FIRE      = ResourceLocation.fromNamespaceAndPath(ISS_NS, "fire");
    public static final ResourceLocation ICE       = ResourceLocation.fromNamespaceAndPath(ISS_NS, "ice");
    public static final ResourceLocation LIGHTNING = ResourceLocation.fromNamespaceAndPath(ISS_NS, "lightning");
    public static final ResourceLocation HOLY      = ResourceLocation.fromNamespaceAndPath(ISS_NS, "holy");
    public static final ResourceLocation ENDER     = ResourceLocation.fromNamespaceAndPath(ISS_NS, "ender");
    public static final ResourceLocation BLOOD     = ResourceLocation.fromNamespaceAndPath(ISS_NS, "blood");
    public static final ResourceLocation EVOCATION = ResourceLocation.fromNamespaceAndPath(ISS_NS, "evocation");
    public static final ResourceLocation NATURE    = ResourceLocation.fromNamespaceAndPath(ISS_NS, "nature");
    public static final ResourceLocation ELDRITCH  = ResourceLocation.fromNamespaceAndPath(ISS_NS, "eldritch");

    public static final ResourceLocation PROJECTILE     = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "projectile");
    public static final ResourceLocation CHANNEL        = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "channel");
    public static final ResourceLocation SUMMON         = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "summon");
    public static final ResourceLocation MOBILITY       = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "mobility");
    public static final ResourceLocation WEAPON_CASTER  = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "weapon_caster");
    public static final ResourceLocation UTILITY        = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "utility");
    /**
     * Artifice — the twelve Tinker's Construct Powers (spec §11.1).
     *
     * <p>A seventh cross-cutting category rather than a new field on {@link Power}: the
     * prerequisite chain, the screen's grouping and the addon-school tolerance all key on the
     * school id already, and a parallel axis would fork every one of them.
     */
    public static final ResourceLocation TINKERING     = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "tinkering");
    public static final ResourceLocation ANGLING       = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "angling");
    public static final ResourceLocation WEAPON_MASTERY = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "weapon_mastery");
    public static final ResourceLocation AQUAMANCY = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "aquamancy");

    private PowerSchool() {}

    public static boolean isCrossCutting(ResourceLocation schoolId) {
        return schoolId != null && RunicSkills.MOD_ID.equals(schoolId.getNamespace());
    }

    public static boolean isIssSchool(ResourceLocation schoolId) {
        return schoolId != null && ISS_NS.equals(schoolId.getNamespace());
    }
}
