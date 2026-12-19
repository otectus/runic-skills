package com.otectus.runicskills.gametest.immersive;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import com.otectus.runicskills.integration.lock.GateRule;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.ImmersiveStationGateProvider;
import com.otectus.runicskills.integration.lock.ImmersiveToolLockProvider;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerAvailability;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * The Immersive foundation that must hold in every profile: with a mod absent, its perks are
 * unregistered, its Powers are registered but unavailable, its providers are silent and its status
 * row says so; with it present, the reviewed station and tool rules exist, ownership of its
 * namespace is claimed, and the status row is active with every seam this build wants.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class ImmersiveFoundationGameTest {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void statusRowsDescribeEveryModOfTheSeries(GameTestHelper helper) {
        List<ImmersiveCompatibilityStatus.Row> rows = ImmersiveCompatibilityStatus.rows();
        if (rows.size() != ImmersivePresence.ALL.size()) throw new GameTestAssertException("one row per mod, got " + rows.size());
        for (ImmersiveCompatibilityStatus.Row row : rows) {
            boolean loaded = ImmersivePresence.isLoaded(row.modId());
            if (!loaded && row.state() != ImmersiveCompatibilityStatus.State.ABSENT) {
                throw new GameTestAssertException(row.modId() + " is not installed but reads " + row.state());
            }
            if (loaded && row.state() != ImmersiveCompatibilityStatus.State.ACTIVE) {
                throw new GameTestAssertException(row.modId() + " is installed but reads " + row.describe());
            }
            if (loaded && !row.missingSeams().isEmpty()) {
                throw new GameTestAssertException(row.modId() + " was built for 1.1.0 seams that this jar lacks: " + row.missingSeams());
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void perksExistExactlyWhenTheirModDoes(GameTestHelper helper) {
        expectPerk(ImmersivePresence.SMITHING, RegistryPerks.IMS_TRUE_TEMPER != null, "ims_true_temper");
        expectPerk(ImmersivePresence.TANNING, RegistryPerks.IMT_TIGHT_STITCH != null, "imt_tight_stitch");
        expectPerk(ImmersivePresence.ENCHANTING, RegistryPerks.IME_ATTUNED_HANDS != null, "ime_attuned_hands");
        expectPerk(ImmersivePresence.JEWELRY, RegistryPerks.IMJ_STEADY_SETTING != null, "imj_steady_setting");
        expectPerk(ImmersivePresence.APOTHEOSIS, RegistryPerks.IMA_PRACTICED_HANDS != null, "ima_practiced_hands");
        helper.succeed();
    }

    private static void expectPerk(String modId, boolean registered, String id) {
        if (registered != ImmersivePresence.isLoaded(modId)) {
            throw new GameTestAssertException(id + " registered=" + registered + " but " + modId + " loaded=" + ImmersivePresence.isLoaded(modId));
        }
    }

    @GameTest(template = EMPTY)
    public static void artisanPowersAreRegisteredEverywhereAndAvailableOnlyWithTheirMod(GameTestHelper helper) {
        for (String id : ImmersivePowers.ORDER) {
            Power power = RegistryPowers.getPower(id);
            if (power == null) throw new GameTestAssertException(id + " is not registered; a save holding it could not resolve");
            ImmersivePowers.Definition definition = ImmersivePowers.definition(id);
            PowerEligibility.Reason reason = PowerAvailability.reason(power);
            boolean loaded = ImmersivePresence.isLoaded(definition.modId());
            if (!loaded && reason != PowerEligibility.Reason.MISSING_CAPABILITY) {
                throw new GameTestAssertException(id + " without " + definition.modId() + " reads " + reason);
            }
            if (loaded && reason != PowerEligibility.Reason.ELIGIBLE) {
                throw new GameTestAssertException(id + " with " + definition.modId() + " reads " + reason);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stationAndToolRulesFollowPresence(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveStationGateProvider stations = new ImmersiveStationGateProvider();
        ImmersiveToolLockProvider tools = new ImmersiveToolLockProvider();
        boolean anyCrafting = ImmersivePresence.isLoaded(ImmersivePresence.SMITHING)
                || ImmersivePresence.isLoaded(ImmersivePresence.TANNING) || ImmersivePresence.isLoaded(ImmersivePresence.JEWELRY);
        if (stations.isActive(cfg) != anyCrafting) throw new GameTestAssertException("station provider active=" + stations.isActive(cfg));
        List<GateRule> rules = stations.generateGateRules();
        for (GateRule rule : rules) {
            if (!rule.actions().equals(java.util.Set.of(LockAction.INTERACT_BLOCK))) {
                throw new GameTestAssertException("a station rule gates more than operating: " + rule);
            }
            if (!ImmersivePresence.isLoaded(rule.target().id().getNamespace())) {
                throw new GameTestAssertException("a rule for an absent mod: " + rule);
            }
        }
        if (ImmersivePresence.isLoaded(ImmersivePresence.SMITHING)) {
            GateTarget forge = GateTarget.block(new ResourceLocation(ImmersivePresence.SMITHING, "smiths_forge"));
            GateTarget trough = GateTarget.block(new ResourceLocation(ImmersivePresence.SMITHING, "smiths_trough"));
            if (rules.stream().noneMatch(r -> r.target().equals(forge))) throw new GameTestAssertException("the forge is gated");
            if (rules.stream().anyMatch(r -> r.target().equals(trough))) throw new GameTestAssertException("the trough stays ungated");
            if (tools.generateLockItems().stream().noneMatch(i -> i.Item.equals(ImmersivePresence.SMITHING + ":netherite_smithing_hammer"))) {
                throw new GameTestAssertException("netherite smithing hammer has a tier rule");
            }
            if (tools.generateLockItems().stream().anyMatch(i -> i.Item.equals(ImmersivePresence.SMITHING + ":stone_smithing_hammer"))) {
                throw new GameTestAssertException("the stone hammer is the entry tool and stays ungated");
            }
        } else if (!rules.isEmpty() && !anyCrafting) {
            throw new GameTestAssertException("rules without any Immersive crafting mod: " + rules);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void immersiveNamespacesAreOwnedOnlyWhenPresent(GameTestHelper helper) {
        for (String modId : List.of(ImmersivePresence.SMITHING, ImmersivePresence.TANNING, ImmersivePresence.JEWELRY)) {
            boolean owned = LockProviderRegistry.ownerOf(modId + ":anything").isPresent();
            if (owned != ImmersivePresence.isLoaded(modId)) {
                throw new GameTestAssertException(modId + " owned=" + owned + " loaded=" + ImmersivePresence.isLoaded(modId));
            }
        }
        // The seam probe answers false, never throws, for an absent class.
        if (!ImmersivePresence.isLoaded(ImmersivePresence.TANNING)
                && ImmersiveSeams.available(ImmersiveSeams.Seam.TANNING_STITCHED_EVENT)) {
            throw new GameTestAssertException("a seam of an absent mod reads available");
        }
        helper.succeed();
    }
}
