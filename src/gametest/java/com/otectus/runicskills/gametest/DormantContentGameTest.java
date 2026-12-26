package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.powers.PowerAvailability;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerTier;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Removing an optional mod loses nothing and frees nothing (L02, §15.1).
 *
 * <p>This run <em>is</em> the scenario: this NeoForge 1.21.1 edition omits the Tinkers' Construct
 * integration ({@code OmittedIntegrations.TINKERS}), so every {@code tc_} perk id in a save is a name
 * the registry cannot resolve and every {@code tc_} Power is registered but can never become
 * available, whatever jar is installed. What §15.1 requires of that state is three separate things,
 * and each is a different mechanism:
 *
 * <ul>
 *   <li>the saved ids survive a load and save, so reinstalling the mod restores the player's
 *       selection rather than a blank slate;</li>
 *   <li>an unresolvable perk id charges nothing against the active-perk budget, because a perk that
 *       cannot be shown or switched off must not be able to lock a player out of the rest;</li>
 *   <li>nothing becomes active on its own. A Power whose capability is missing is refused at the
 *       eligibility gate, and re-equipping it has to pass every requirement again — "never activate
 *       over-capacity content automatically".</li>
 * </ul>
 *
 * <p>{@code PerkBudgetDormancyGameTest} covers the budget arithmetic on its own; this is the round
 * trip and the activation rule around it.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class DormantContentGameTest {

    private static final String EMPTY = "empty";

    /** A perk id from the Tinkers' set, which is not registered on a server without that mod. */
    private static final String DORMANT_PERK = "tc_material_harmony";

    /** A Power from the Artifice set, which is registered everywhere but inert without the mod. */
    private static final String DORMANT_MARK = "tc_quench";

    @GameTest(template = EMPTY)
    public static void savedTinkersSelectionsSurviveALoadAndSave(GameTestHelper helper) {
        CompoundTag saved = new CompoundTag();
        saved.putInt("perk." + DORMANT_PERK, 1);
        ListTag marks = new ListTag();
        marks.add(StringTag.valueOf(DORMANT_MARK));
        saved.put("power.equippedMarks", marks);

        SkillCapability capability = new SkillCapability();
        capability.deserializeNBT(saved);
        CompoundTag written = capability.serializeNBT();

        if (written.getInt("perk." + DORMANT_PERK) != 1) {
            throw new GameTestAssertException("the saved rank of " + DORMANT_PERK + " was dropped on "
                    + "the first save; uninstalling a mod must not erase what the player bought");
        }
        if (!capability.getEquippedPowers(PowerTier.MARK).contains(DORMANT_MARK)) {
            throw new GameTestAssertException("an equipped Power was unequipped by a load");
        }
        ListTag writtenMarks = written.getList("power.equippedMarks", net.minecraft.nbt.Tag.TAG_STRING);
        if (writtenMarks.isEmpty() || !writtenMarks.getString(0).equals(DORMANT_MARK)) {
            throw new GameTestAssertException("the equipped Power was not written back");
        }
        helper.succeed();
    }

    /** The Immersive series follows the same rule: registered everywhere, available with its mod. */
    @GameTest(template = EMPTY)
    public static void immersiveContentIsDormantWithoutItsMod(GameTestHelper helper) {
        boolean present = com.otectus.runicskills.integration.ImmersivePresence.isLoaded(
                com.otectus.runicskills.integration.ImmersivePresence.SMITHING);
        if (com.otectus.runicskills.registry.availability.Availability.of(RegistryPerks.getPerk("ims_true_temper")).usable() != present) {
            throw new GameTestAssertException("ims_true_temper is " + (present ? "un" : "") + "available while Immersive Smithing loaded=" + present);
        }
        SkillCapability capability = new SkillCapability();
        capability.perkRank.put("ims_true_temper", 1);
        int counted = RegistryPerks.countEnabledPerks(capability);
        if (counted != (present ? 1 : 0)) {
            throw new GameTestAssertException("a dormant Immersive perk id was charged against the budget (" + counted + ")");
        }
        Power power = RegistryPowers.getPower("ims_quenching_breath");
        if (power == null) throw new GameTestAssertException("ims_quenching_breath is registered on every install");
        // The Immersive series is omitted from this edition, so the dormant reason is the omission
        // itself, not a missing mod: installing a jar with that id would not make the Power available.
        if (PowerAvailability.reason(power) != PowerEligibility.Reason.OMITTED_INTEGRATION) {
            throw new GameTestAssertException("an omitted-family Power reads " + PowerAvailability.reason(power)
                    + "; the player would be told to install a mod this edition does not support");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aDormantPerkIdCostsNoBudget(GameTestHelper helper) {
        // The same class runs in both profiles, so the id being asked about has to be one that is
        // dormant in each. With Tinkers' absent that is the real perk id; with Tinkers' present the
        // real id is live content and must count, and the dormant case is any tc_ id this build does
        // not have. Both halves are asserted wherever they apply.
        boolean present = com.otectus.runicskills.registry.availability.Availability.of(RegistryPerks.getPerk(DORMANT_PERK)).usable();

        SkillCapability capability = new SkillCapability();
        capability.perkRank.put(DORMANT_PERK, 1);
        int counted = RegistryPerks.countEnabledPerks(capability);
        if (counted != (present ? 1 : 0)) {
            throw new GameTestAssertException(present
                    ? "a registered Tinkers' perk at rank 1 counted " + counted
                    : "a dormant perk id was charged against the budget (" + counted + "); the "
                      + "player cannot see it, use it or switch it off");
        }

        SkillCapability unresolvable = new SkillCapability();
        unresolvable.perkRank.put("tc_a_perk_no_build_of_this_mod_registers", 1);
        int dormant = RegistryPerks.countEnabledPerks(unresolvable);
        if (dormant != 0) {
            throw new GameTestAssertException("an unresolvable tc_ perk id was charged against the "
                    + "budget (" + dormant + "); removing an add-on would freeze the player's other "
                    + "perks until they respec");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void anUnavailablePowerIsNeitherActiveNorReEquippable(GameTestHelper helper) {
        Power power = RegistryPowers.getPower(DORMANT_MARK);
        if (power == null) {
            throw new GameTestAssertException(DORMANT_MARK + " is not registered; the Artifice "
                    + "Powers are registered on every install so a save holding one still resolves");
        }
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "dormant_content");
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException("player has no skill capability");
        capability.equippedMarks.add(DORMANT_MARK);

        PowerEligibility.Result active = PowerEligibility.evaluateActive(player, power);
        if (active.eligible()) {
            throw new GameTestAssertException("an Artifice Power was active with no native seam "
                    + "behind it; an unavailable Power must contribute no effect");
        }
        // Tinkers' is omitted from this edition, so the reason is the omission whether or not a jar
        // with that id is installed; anything else would tell the player the wrong remedy.
        if (active.reason() != PowerEligibility.Reason.OMITTED_INTEGRATION) {
            throw new GameTestAssertException("the Power was refused for " + active.reason()
                    + " rather than for the omitted integration; the dormant reason a player is "
                    + "shown would be the wrong one");
        }

        // And it cannot quietly become active again: equipping goes through the same gate, which
        // still refuses. Nothing in the load path bypasses it.
        PowerEligibility.Result equip = PowerEligibility.evaluateEquip(player, power);
        if (equip.eligible()) {
            throw new GameTestAssertException("an unavailable Power could be equipped; saved intent "
                    + "is preserved but activation has to be revalidated");
        }
        helper.succeed();
    }

    /**
     * The "supported but not installed" case, on a retained integration: an Iron's Spells Power with
     * Iron's absent is refused for the missing dependency, actively and at equip time. With Iron's
     * installed the Power is live content and this has nothing to assert.
     */
    @GameTest(template = EMPTY)
    public static void aPowerOfAnAbsentSupportedModIsRefusedForTheDependency(GameTestHelper helper) {
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) {
            helper.succeed();
            return;
        }
        Power power = null;
        for (Power candidate : RegistryPowers.getCachedValues()) {
            if ("irons_spellbooks".equals(candidate.requiredModId)
                    && !com.otectus.runicskills.integration.OmittedIntegrations.isOmitted(candidate.getName())) {
                power = candidate;
                break;
            }
        }
        if (power == null) throw new GameTestAssertException("no Iron's Spells Power is registered on this install");
        if (PowerAvailability.reason(power) != PowerEligibility.Reason.MISSING_DEPENDENCY) {
            throw new GameTestAssertException(power.getName() + " reads " + PowerAvailability.reason(power)
                    + " with Iron's Spells absent; expected MISSING_DEPENDENCY");
        }
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "dormant_irons");
        if (PowerEligibility.evaluateActive(player, power).eligible() || PowerEligibility.evaluateEquip(player, power).eligible()) {
            throw new GameTestAssertException(power.getName() + " was active or equippable without Iron's Spells");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void parcoolsSelectionsRemainDormantWhenAbsent(GameTestHelper helper) {
        boolean supported = com.otectus.runicskills.integration.ParCoolPresence.isSupported();
        if (com.otectus.runicskills.registry.availability.Availability.of(RegistryPerks.getPerk("parcool_crawl")).usable() != supported) {
            throw new GameTestAssertException("parcool_crawl does not follow whether ParCool is supported (" + supported + ")");
        }
        if (com.otectus.runicskills.registry.availability.Availability.of(com.otectus.runicskills.registry.RegistryPassives.getPassive("parcool_max_stamina")).usable()
                != com.otectus.runicskills.integration.ParCoolPresence.usesParCoolStamina()) {
            throw new GameTestAssertException("parcool_max_stamina does not follow who owns stamina");
        }
        boolean fastRunSpeedSupported = com.otectus.runicskills.integration.ParCoolPresence.isFastRunSpeedSupported();
        if (com.otectus.runicskills.registry.availability.Availability.of(com.otectus.runicskills.registry.RegistryPassives.getPassive("parcool_fast_run_speed")).usable() != fastRunSpeedSupported) {
            throw new GameTestAssertException("parcool_fast_run_speed availability mismatch with isFastRunSpeedSupported=" + fastRunSpeedSupported);
        }

        CompoundTag saved = new CompoundTag();
        saved.putInt("perk.parcool_crawl", 1);
        SkillCapability capability = new SkillCapability();
        capability.deserializeNBT(saved);
        CompoundTag written = capability.serializeNBT();

        if (written.getInt("perk.parcool_crawl") != 1) {
            throw new GameTestAssertException("saved rank of parcool_crawl was dropped on save round-trip");
        }
        int counted = RegistryPerks.countEnabledPerks(capability);
        if (counted != 0) {
            throw new GameTestAssertException("parcool_crawl should charge 0 budget (dormant when absent, exempt by default when present), got " + counted);
        }
        helper.succeed();
    }
}
