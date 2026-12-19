package com.otectus.runicskills.integration.tconstruct;

import net.minecraftforge.fml.ModList;
import org.apache.maven.artifact.versioning.ArtifactVersion;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which Tinker's Construct this server is actually running, decided once at startup.
 *
 * <p>Tinkers' publishes no version constant — {@code TConstruct} exposes only {@code MOD_ID} — so
 * the loaded version comes from Forge's own mod container. It is read here, once, and never
 * probed for again: the alternative, reflectively testing for a signature at each call site, is
 * both slower and a different answer per site, which is exactly how an integration ends up half
 * applied.
 *
 * <p>The distinction matters because the two supported lines differ at the one seam this mod
 * injects into for wear. 3.11's {@code ToolDamageUtil.damage} has four parameters, walks the
 * {@code onDamageTool} hooks and commits through {@code directDamage}; 3.12 moved that body into
 * a five-parameter overload that also carries a {@code ModifierId} cause (and renamed the hook to
 * {@code beforeDamageTool}), leaving the four-parameter method as a one-line delegate. A redirect
 * written for one never matches the other, so each line has its own wear mixin and the profile
 * says which may apply. The two station seams — {@code TinkerStationBlockEntity.onCraft} and the
 * three accessors of {@code LazyResultContainer} — are bytecode-identical between 3.11.2.166 and
 * 3.12.0.220 (compared instruction by instruction, constant-pool indices aside), so the same two
 * mixins serve both lines. Everything else this mod injects into was read on 3.11 only and stays
 * off 3.12 until it is read there too: a hook that happens to match is not a hook that was
 * verified.
 */
public enum TConstructProfile {

    /** 3.11.x — the line this release is compiled and tested against. */
    STABLE_311,

    /**
     * 3.12.x — the Tinkering durability seams verified and applied; the rest conservative.
     *
     * <p>Precision Tools, Lucky Break and Tinker's Touch reach native tools through
     * {@link #BETA_312_MIXINS}. The sixteen Tinkers'-specific perks, the Artifice Powers, the
     * keystone service and the add-on perks stay dormant here (see
     * {@link #verifiesNativeContent()} and {@code TConstructCompatibilityStatus.Capability.NATIVE_CONTENT}).
     */
    BETA_312,

    /**
     * Anything else, including a version string that could not be read at all. Conservative mode:
     * classification and repair still work, because those are ordinary API calls, and nothing is
     * injected, because an unverified bytecode shape is not something to inject into.
     */
    UNKNOWN;

    /** The mod id, in one place, so a typo cannot silently mean "absent". */
    public static final String MOD_ID = "tconstruct";

    /** The leading {@code major.minor} of a version string. Anchored, so a prefix cannot match. */
    private static final Pattern MAJOR_MINOR = Pattern.compile("^([0-9]+)\\.([0-9]+)");

    /**
     * The Tinkers'-targeting mixins verified against the 3.12 line, by simple name.
     *
     * <p>Exactly the seams the Tinkering durability perks need: the 3.12 shape of the wear
     * redirect, and the two station seams that were found identical. The table lives on the
     * profile because the mixin plugin reads the profile before any mod constructs, and the hook
     * ledger, the bootstrap's diagnostic and the GameTest registrar all have to agree with it —
     * one table, four readers.
     */
    private static final Set<String> BETA_312_MIXINS = Set.of(
            "MixToolDamageUtil312", "MixTinkerStationBlockEntity", "MixLazyResultContainer");

    /**
     * The mixins that exist only for the 3.12 shape. 3.11 has no five-parameter {@code damage}
     * for the 3.12 redirect to match, so offering it there would be a hook that applies to nothing
     * and a warning in every 3.11 log.
     */
    private static final Set<String> BETA_312_ONLY_MIXINS = Set.of("MixToolDamageUtil312");

    /**
     * The profile for the currently loaded Tinkers', or {@link #UNKNOWN} when it is absent or its
     * version does not parse.
     */
    public static TConstructProfile detect() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(container -> of(container.getModInfo().getVersion()))
                .orElse(UNKNOWN);
    }

    /** The raw version string, for the startup log and the diagnostics, or {@code "absent"}. */
    public static String detectVersion() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("absent");
    }

    /**
     * Maps a version to a profile by major and minor only; patch releases never differ.
     *
     * <p><b>Read from the string, not from the parsed fields.</b> Tinkers' versions its releases as
     * four numbers — {@code 3.11.2.166} — and Maven's {@code DefaultArtifactVersion}, which is what
     * Forge hands out, does not recognise a fourth component: it gives up on the numeric parse and
     * reports the whole string as a qualifier with major version 0. Trusting
     * {@code getMajorVersion()} therefore classified the exact build this release is compiled
     * against as UNKNOWN and silently dropped it into conservative mode. The anchored pattern below
     * reads the two numbers that are actually there.
     */
    public static TConstructProfile of(ArtifactVersion version) {
        if (version == null) return UNKNOWN;
        Matcher matcher = MAJOR_MINOR.matcher(version.toString());
        if (!matcher.find()) return UNKNOWN;
        if (!"3".equals(matcher.group(1))) return UNKNOWN;
        return switch (matcher.group(2)) {
            case "11" -> STABLE_311;
            case "12" -> BETA_312;
            default -> UNKNOWN;
        };
    }

    /**
     * Whether the named Tinkers'-targeting mixin may be applied on this profile.
     *
     * <p>3.11 is the line this release is compiled against, so every hook — core and add-on alike
     * — was read there and is allowed, bar the 3.12-only shape. 3.12 allows the three seams in
     * {@link #BETA_312_MIXINS} and nothing else. An unrecognised version allows nothing.
     */
    public boolean allowsMixin(String simpleName) {
        if (simpleName == null) return false;
        return switch (this) {
            case STABLE_311 -> !BETA_312_ONLY_MIXINS.contains(simpleName);
            case BETA_312 -> BETA_312_MIXINS.contains(simpleName);
            case UNKNOWN -> false;
        };
    }

    /** Whether this profile allows any Tinkers'-targeting mixin at all. {@link #UNKNOWN} never does. */
    public boolean allowsMixins() {
        return this != UNKNOWN;
    }

    /**
     * Whether the Tinkers'-specific content — the sixteen {@code tc_} perks, the twelve Artifice
     * Powers, the keystone service and the add-on perks — was verified against this line.
     *
     * <p>Only the line this release is compiled against. A seam that applies on 3.12 proves the
     * injection point; the perk logic above it reads a dozen other native types (overslime
     * shields, modifier levels, station recipes, repair factors) that were read on 3.11 and nowhere
     * else, so that content stays dormant on 3.12 and the diagnostic says so.
     */
    public boolean verifiesNativeContent() {
        return this == STABLE_311;
    }
}
