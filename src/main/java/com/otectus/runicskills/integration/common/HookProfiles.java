package com.otectus.runicskills.integration.common;

import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The exact third-party builds each optional-mod mixin was read against, and what happened to every
 * mixin that is gated on one.
 *
 * <p>A mixin into another mod's bytecode is only as good as the descriptor it was written for, so
 * each optional-mod mixin applies only to the version of its target that its selectors were checked
 * against ({@code gradle/verification.gradle}'s {@code checkMixinTargets} reads them from the pinned
 * jar). Applied that way, each injector can state {@code require = 1}: a mismatch is a build failure,
 * not a silent no-op. Any other installed version gets none of the profile's mixins and an
 * {@code unsupported-version} row in {@code /runicskills integrations} and the status report, while the
 * event-based half of the integration (public API only) keeps working.
 *
 * <p>Read by {@code RunicSkillsMixinPlugin} during class transformation, before any mod is constructed,
 * so it uses the pre-construct {@link LoadingModList} and names no optional types.
 */
public final class HookProfiles {
    private HookProfiles() {}

    /** One verified build of a target mod and the mixins written against it. */
    public record Profile(String modId, String version, List<String> mixins) {
        public boolean owns(String mixinSimpleName) {
            return mixins.contains(mixinSimpleName);
        }
    }

    public static final Profile APOTHEOSIS = new Profile("apotheosis", "8.9.0",
            List.of("MixSalvagingMenu", "MixReforgingResultSlot"));
    public static final Profile APOTHIC_ENCHANTING = new Profile("apothic_enchanting", "1.6.4",
            List.of("MixApothEnchantmentMenu"));
    public static final Profile BETTER_COMBAT = new Profile("bettercombat", "2.4.0+1.21.1",
            List.of("MixPlayerOffhandSlot"));
    public static final Profile ARS_NOUVEAU = new Profile("ars_nouveau", "5.13.5",
            List.of("MixArsSpellPayment"));
    public static final Profile POINT_BLANK = new Profile("pointblank", "2.2.0",
            List.of("MixGunItem"));
    public static final Profile IRONS_SPELLBOOKS = new Profile("irons_spellbooks", "1.21.1-3.16.3",
            List.of("MixTrueInvisibilityEffect", "MixAbstractMagicProjectile", "MixCreeperHeadProjectile",
                    "WallOfFireEntityAccess"));
    public static final Profile MINECOLONIES = new Profile("minecolonies", "1.1.1403-1.21.1",
            List.of("MixPathingStuckHandler"));
    public static final Profile APPRENTICES_CODEX = new Profile("apprenticecodex", "1.0.1",
            List.of("MixSpellDispenserCastHelper"));
    public static final Profile PARCOOL = new Profile("parcool", "4.0.2.0",
            List.of("MixParCoolParkourability", "MixParCoolActionCapabilities",
                    "MixParCoolGuiHelper", "MixParCoolSettingScreen"));
    public static final Profile PARCOOL_V3 = new Profile("parcool", "3.4.3.3",
            List.of("MixParCoolV3Parkourability", "MixParCoolV3ActionInfo",
                    "MixParCoolV3PlayerDamageHandler", "MixParCoolV3ActionStatePayload"));

    public static final List<Profile> ALL = List.of(APOTHEOSIS, APOTHIC_ENCHANTING, BETTER_COMBAT, ARS_NOUVEAU,
            POINT_BLANK, IRONS_SPELLBOOKS, MINECOLONIES, APPRENTICES_CODEX, PARCOOL, PARCOOL_V3);

    /**
     * What the mixin plugin decided for one mixin. {@code APPLIED} means Mixin was told to apply it;
     * whether it actually merged is a separate fact, recorded by {@link #recordMerged} and checked by
     * {@code MixinAudit}.
     */
    public enum Decision {
        APPLIED,
        /** The mod the mixin targets is not installed. */
        ABSENT,
        /** The target mod is installed at a version the selectors were not read against. */
        UNSUPPORTED_VERSION,
        /** The target mod's version matches but its file is not the inspected artifact (SHA-256). */
        UNVERIFIED_ARTIFACT,
        /** Switched off by configuration (a restart-required flag). */
        DISABLED,
        /** Another mod owns this concern (the item-count representation), so this mixin stands down. */
        DEFERRED
    }

    /** Every gated mixin's decision, recorded as Mixin asks; read by the status command. */
    private static final Map<String, String> DECISIONS = new ConcurrentHashMap<>();

    public static Optional<Profile> profileOf(String mixinSimpleName) {
        for (Profile profile : ALL) {
            if (profile.owns(mixinSimpleName)) return Optional.of(profile);
        }
        return Optional.empty();
    }

    /** Mixins gated on the verified Simply More artifact (IntegrationModule.SIMPLY_MORE). */
    public static final List<String> SIMPLY_MORE_MIXINS = List.of("MixMimicryTransition", "MixMimicryTimeline", "MixNativeShieldDisable");
    /** Mixins gated on the verified Simply Swords artifact (IntegrationModule.SIMPLY_SWORDS). */
    public static final List<String> SIMPLY_SWORDS_MIXINS = List.of("MixPrimaryWeaponHit", "MixPlayerWeaponWear",
            "MixSwordOrdinaryWear", "MixSwordMiningWear", "MixGemWearContext", "MixManualWeaponInput", "MixWeaponKeyInput",
            "MixWeaponActivation", "MixWeaponManaPayment", "MixNativeGemEffect", "MixReleasedWeapon", "MixReturnedWeaponPickup",
            "MixNativeGemSummon", "MixNativeGemHealing", "MixPassiveGemEffect", "MixManualGemEffect", "MixGemMomentum");
    /** Mixins gated on the verified Tide artifact (IntegrationModule.TIDE). */
    public static final List<String> TIDE_MIXINS = List.of("MixTideFishingRodItem", "MixTideCastLifecycle", "MixTideFishingHook",
            "MixTideBaitLifecycle", "MixTideBaitContents", "MixTideNormalWindow", "MixTideSpeciesRoll", "MixTideSpeciesWeight");

    /** The optional mod a mixin's hook belongs to, or empty for a vanilla/NeoForge target. */
    public static Optional<String> ownerMod(String mixinSimpleName) {
        Optional<Profile> profile = profileOf(mixinSimpleName);
        if (profile.isPresent()) return Optional.of(profile.get().modId());
        if (SIMPLY_MORE_MIXINS.contains(mixinSimpleName)) return Optional.of("simplymore");
        if (SIMPLY_SWORDS_MIXINS.contains(mixinSimpleName)) return Optional.of("simplyswords");
        if (TIDE_MIXINS.contains(mixinSimpleName)) return Optional.of("tide");
        return Optional.empty();
    }

    /** The installed version of {@code modId}, or null when it is not installed. */
    public static String installedVersion(String modId) {
        LoadingModList list = LoadingModList.get();
        if (list == null) return null;
        var file = list.getModFileById(modId);
        if (file == null) return null;
        return file.getMods().stream().filter(mod -> modId.equals(mod.getModId()))
                .map(mod -> mod.getVersion().toString()).findFirst().orElse(null);
    }

    /** Whether any verified hook profile for {@code modId} targets {@code installedVersion}. */
    public static boolean isAnyVerifiedVersion(String modId, String installedVersion) {
        if (modId == null || installedVersion == null) return false;
        for (Profile p : ALL) {
            if (modId.equals(p.modId()) && installedVersion.equals(p.version())) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code profile}'s target is installed at exactly the verified version, recording why not. */
    public static boolean applies(String mixinSimpleName, Profile profile) {
        String installed = installedVersion(profile.modId());
        Decision decision;
        String detail;
        if (installed == null) {
            decision = Decision.ABSENT;
            detail = profile.modId() + " absent";
        } else if (profile.version().equals(installed)) {
            decision = Decision.APPLIED;
            detail = profile.modId() + " " + installed;
        } else if (isAnyVerifiedVersion(profile.modId(), installed)) {
            decision = Decision.DEFERRED;
            detail = profile.modId() + " " + installed + " (handled by sibling profile; this hook targets " + profile.version() + ")";
        } else {
            decision = Decision.UNSUPPORTED_VERSION;
            detail = profile.modId() + " " + installed + " (verified: " + profile.version() + ")";
        }
        record(mixinSimpleName, decision, detail);
        return decision == Decision.APPLIED;
    }

    public static void record(String mixinSimpleName, Decision decision, String detail) {
        DECISIONS.put(mixinSimpleName, decision.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-') + ": " + detail);
        VERDICTS.put(mixinSimpleName, decision);
    }

    /** Records a decision unless a more specific one (from {@link #applies}) is already there. */
    public static void recordIfAbsent(String mixinSimpleName, Decision decision, String detail) {
        if (!VERDICTS.containsKey(mixinSimpleName)) record(mixinSimpleName, decision, detail);
    }

    public static Map<String, String> decisions() {
        return Map.copyOf(DECISIONS);
    }

    /** The decision for one mixin, or empty when the plugin was never asked about it. */
    public static Optional<Decision> decision(String mixinSimpleName) {
        return Optional.ofNullable(VERDICTS.get(mixinSimpleName));
    }

    private static final Map<String, Decision> VERDICTS = new ConcurrentHashMap<>();
    /** Mixin (fully qualified) -> targets the plugin was asked about (dotted names). */
    private static final Map<String, java.util.Set<String>> TARGETS = new ConcurrentHashMap<>();
    /** Mixin (fully qualified) -> targets Mixin reported applying it to (postApply). */
    private static final Map<String, java.util.Set<String>> MERGED = new ConcurrentHashMap<>();

    /** Called by the plugin for every (target, mixin) pair Mixin asks about. */
    public static void recordTarget(String mixinClassName, String targetClassName) {
        TARGETS.computeIfAbsent(mixinClassName, k -> ConcurrentHashMap.newKeySet()).add(targetClassName.replace('/', '.'));
    }

    /** Called by the plugin's postApply: Mixin has applied this mixin to this target. */
    public static void recordMerged(String mixinClassName, String targetClassName) {
        MERGED.computeIfAbsent(mixinClassName, k -> ConcurrentHashMap.newKeySet()).add(targetClassName.replace('/', '.'));
    }

    public static Map<String, java.util.Set<String>> targets() {
        Map<String, java.util.Set<String>> copy = new java.util.TreeMap<>();
        TARGETS.forEach((mixin, targets) -> copy.put(mixin, java.util.Set.copyOf(targets)));
        return copy;
    }

    public static java.util.Set<String> merged(String mixinClassName) {
        java.util.Set<String> targets = MERGED.get(mixinClassName);
        return targets == null ? java.util.Set.of() : java.util.Set.copyOf(targets);
    }
}
