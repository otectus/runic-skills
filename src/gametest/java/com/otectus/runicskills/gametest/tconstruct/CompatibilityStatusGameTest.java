package com.otectus.runicskills.gametest.tconstruct;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus.Capability;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus.Status;
import com.otectus.runicskills.integration.tconstruct.TConstructProfile;
import com.otectus.runicskills.integration.tconstruct.TConstructHookLedger;
import com.otectus.runicskills.integration.tconstruct.TConstructPowers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.util.List;

/**
 * Spec §14.4: the compatibility diagnostic says what is actually happening, not what was intended.
 *
 * <p>Three lines, three answers. The compile line (3.11) has every seam and the whole native
 * catalogue. The 3.12 line has the three Tinkering durability seams — the one the 2.4.0 report was
 * about — and keeps the Tinkers'-specific perks and Powers dormant under
 * {@code Capability.NATIVE_CONTENT}, because a seam that applies on a newer build proves the hook
 * and not the perk logic above it. An unrecognised build still gets classification and repair,
 * because those are ordinary API calls, and nothing is injected. The diagnostic has to distinguish
 * all of it — "unsupported" for the lot would be a lie in one direction and useless in the other.
 *
 * <p>The profile table is asserted against the pure mapping rather than by running a second server:
 * a gametest cannot change the Tinkers' jar underneath itself, and the decisions that would differ
 * are entirely {@link TConstructProfile#allowsMixin} and {@link TConstructProfile#verifiesNativeContent}.
 */
@PrefixGameTestTemplate(false)
public class CompatibilityStatusGameTest {

    private static final String EMPTY = "empty";

    /** The seams a hook ledger entry stands behind, bar the wear pair, which has one shape per line. */
    private static final List<String> SHARED_CORE_MIXINS = List.of(
            "MixToolHarvestLogic", "MixTinkerStationBlockEntity", "MixLazyResultContainer",
            "MixModifiableBowItem", "MixModifiableCrossbowItem", "MixThrownTool", "MixThrowingModule",
            "MixMeltingModule", "MixCastingBlockEntity");

    /** On whichever line is loaded, exactly the capabilities that line verified are available. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void loadedProfileReportsOnlyItsAvailableCapabilities(GameTestHelper helper) {
        TConstructCompatibilityStatus status = TConstructCompatibilityStatus.current();
        switch (status.profile()) {
            case STABLE_311 -> {
                for (Capability capability : new Capability[]{Capability.CLASSIFICATION, Capability.REPAIR,
                        Capability.WEAR_AVOIDANCE, Capability.WORKMANSHIP, Capability.STATION_TRANSACTIONS,
                        Capability.HARVEST_AOE, Capability.PROJECTILES, Capability.WORKSHOP,
                        Capability.KEYSTONE, Capability.NATIVE_CONTENT}) {
                    expect(status, capability, Status.SUPPORTED);
                }
                // A pack that switches it off must read that, rather than that it is broken.
                expect(status, Capability.STACK_REQUIREMENTS,
                        HandlerCommonConfig.HANDLER.instance().enableTConstructLockItems
                                ? Status.SUPPORTED : Status.DISABLED_BY_CONFIG);
                expectApplied("MixToolDamageUtil", true);
                expectApplied("MixToolDamageUtil312", false);
            }
            case BETA_312 -> {
                // The Tinkering durability seams: verified on 3.12 and applied.
                expect(status, Capability.WEAR_AVOIDANCE, Status.SUPPORTED);
                expect(status, Capability.WORKMANSHIP, Status.SUPPORTED);
                expect(status, Capability.STATION_TRANSACTIONS, Status.SUPPORTED);
                expectApplied("MixToolDamageUtil312", true);
                expectApplied("MixToolDamageUtil", false);
                // Everything else: read on 3.11 only, and honest about it.
                for (Capability capability : new Capability[]{Capability.CLASSIFICATION, Capability.REPAIR,
                        Capability.HARVEST_AOE, Capability.PROJECTILES, Capability.WORKSHOP,
                        Capability.KEYSTONE, Capability.NATIVE_CONTENT}) {
                    expect(status, capability, Status.VERSION_UNVERIFIED);
                }
                expectNoArtificePower();
            }
            case UNKNOWN -> {
                for (Capability capability : new Capability[]{Capability.WEAR_AVOIDANCE,
                        Capability.STATION_TRANSACTIONS, Capability.HARVEST_AOE,
                        Capability.PROJECTILES, Capability.WORKSHOP, Capability.NATIVE_CONTENT}) {
                    if (status.supports(capability) || TConstructHookLedger.hookProblem(capability) == null
                            && capability != Capability.NATIVE_CONTENT) {
                        throw new GameTestAssertException("conservative profile exposed " + capability);
                    }
                }
                expectNoArtificePower();
            }
        }
        helper.succeed();
    }

    /** Every capability carries a reason, because a status with no reason explains nothing. */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void everyCapabilityCarriesAReason(GameTestHelper helper) {
        TConstructCompatibilityStatus status = TConstructCompatibilityStatus.current();
        for (Capability capability : Capability.values()) {
            String reason = status.entry(capability).reason();
            if (reason == null || reason.isBlank()) {
                throw new GameTestAssertException(capability + " reports "
                        + status.entry(capability).status() + " with no reason");
            }
        }
        if (!status.describe().contains(status.version())) {
            throw new GameTestAssertException("the diagnostic summary does not name the version it "
                    + "is describing");
        }
        helper.succeed();
    }

    /**
     * The profile table: 3.11 takes every hook but the 3.12 shape of the wear redirect, 3.12 takes
     * the three durability seams and nothing else, anything unrecognised takes nothing — and only
     * 3.11 vouches for the native catalogue. The hook ledger reads the same table.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void theProfileTableSaysWhichSeamsEachLineGets(GameTestHelper helper) {
        assertProfile("3.11.2.166", TConstructProfile.STABLE_311);
        assertProfile("3.12.0.220", TConstructProfile.BETA_312);
        assertProfile("3.12.1.231", TConstructProfile.BETA_312);
        assertProfile("3.9.1.0", TConstructProfile.UNKNOWN);
        assertProfile("4.0.0.0", TConstructProfile.UNKNOWN);
        if (TConstructProfile.of(null) != TConstructProfile.UNKNOWN) {
            throw new GameTestAssertException("an unreadable version did not resolve to UNKNOWN");
        }

        TConstructProfile stable = TConstructProfile.STABLE_311;
        TConstructProfile beta = TConstructProfile.BETA_312;
        TConstructProfile unknown = TConstructProfile.UNKNOWN;
        for (String mixin : SHARED_CORE_MIXINS) {
            expectAllowed(stable, mixin, true);
            expectAllowed(beta, mixin, mixin.equals("MixTinkerStationBlockEntity")
                    || mixin.equals("MixLazyResultContainer"));
            expectAllowed(unknown, mixin, false);
        }
        expectAllowed(stable, "MixToolDamageUtil", true);
        expectAllowed(stable, "MixToolDamageUtil312", false);
        expectAllowed(beta, "MixToolDamageUtil", false);
        expectAllowed(beta, "MixToolDamageUtil312", true);
        expectAllowed(unknown, "MixToolDamageUtil", false);
        expectAllowed(unknown, "MixToolDamageUtil312", false);
        // Add-on hooks ride on the 3.11 line only.
        expectAllowed(stable, "MixToolLevellingUtil", true);
        expectAllowed(beta, "MixToolLevellingUtil", false);

        if (!stable.allowsMixins() || !beta.allowsMixins() || unknown.allowsMixins()) {
            throw new GameTestAssertException("allowsMixins() must be true for 3.11 and 3.12 and false otherwise");
        }
        if (!stable.verifiesNativeContent() || beta.verifiesNativeContent() || unknown.verifiesNativeContent()) {
            throw new GameTestAssertException("only the 3.11 line vouches for the native content");
        }

        // The ledger resolves each capability to the line's own seams.
        expectRequired(Capability.WEAR_AVOIDANCE, stable, List.of("MixToolDamageUtil"));
        expectRequired(Capability.WEAR_AVOIDANCE, beta, List.of("MixToolDamageUtil312"));
        expectRequired(Capability.WEAR_AVOIDANCE, unknown, List.of());
        expectRequired(Capability.STATION_TRANSACTIONS, beta,
                List.of("MixTinkerStationBlockEntity", "MixLazyResultContainer"));
        expectRequired(Capability.HARVEST_AOE, beta, List.of());
        if (TConstructHookLedger.verified(Capability.HARVEST_AOE, beta)
                || !TConstructHookLedger.verified(Capability.HARVEST_AOE, stable)
                || TConstructHookLedger.hookProblem(Capability.HARVEST_AOE, beta) == null) {
            throw new GameTestAssertException("the ledger reports HARVEST_AOE as verified on 3.12, where no seam for it was read");
        }
        helper.succeed();
    }

    private static void assertProfile(String version, TConstructProfile expected) {
        TConstructProfile actual = TConstructProfile.of(new DefaultArtifactVersion(version));
        if (actual != expected) {
            throw new GameTestAssertException("version " + version + " resolved to " + actual
                    + ", expected " + expected);
        }
    }

    private static void expectAllowed(TConstructProfile profile, String mixin, boolean allowed) {
        if (profile.allowsMixin(mixin) != allowed) {
            throw new GameTestAssertException("profile " + profile + (allowed ? " refuses " : " allows ")
                    + mixin + "; the profile table is wrong");
        }
    }

    private static void expectRequired(Capability capability, TConstructProfile profile, List<String> expected) {
        List<String> actual = TConstructHookLedger.required(capability, profile);
        if (!actual.equals(expected)) {
            throw new GameTestAssertException(capability + " on " + profile + " rests on " + actual
                    + ", expected " + expected);
        }
    }

    private static void expectApplied(String mixin, boolean applied) {
        if (TConstructHookLedger.applied(mixin) != applied) {
            throw new GameTestAssertException(mixin + (applied ? " did not apply: " : " applied where it must not: ")
                    + TConstructHookLedger.hookProblem(mixin));
        }
    }

    private static void expectNoArtificePower() {
        for (String id : TConstructPowers.ids()) {
            if (TConstructPowers.unavailable(com.otectus.runicskills.registry.RegistryPowers.getPower(id)) == null) {
                throw new GameTestAssertException("this profile allows Artifice Power " + id
                        + ", whose logic was verified on 3.11 only");
            }
        }
    }

    private static void expect(TConstructCompatibilityStatus status, Capability capability,
                               Status expected) {
        Status actual = status.entry(capability).status();
        if (actual != expected) {
            throw new GameTestAssertException(capability + " reports " + actual + " ("
                    + status.entry(capability).reason() + "); expected " + expected);
        }
    }
}
