package com.otectus.runicskills.gametest.parcool;

import com.alrex.parcool.ParCool;
import com.alrex.parcool.api.ParCoolAttributes;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.action.ParCoolActions;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolActionCatalog;
import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.passive.Passive;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Live NeoForge GameTests for ParCool 4.x Skill Tree integration.
 * Runs only under {@code -PparcoolProfile=true}.
 */
@PrefixGameTestTemplate(false)
public class ParCoolIntegrationGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void allLearnableActionsLockedByDefaultAndNonLearnableRemainUnlocked(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_defaults");
        Parkourability parkourability = Parkourability.get(player);
        if (parkourability == null) {
            throw new GameTestAssertException("Parkourability attachment missing on ServerPlayer");
        }

        for (ParCoolActionCatalog.Entry entry : ParCoolActionCatalog.all()) {
            var actionEntry = ParCool.getActionRegistry().get(
                    ResourceLocation.fromNamespaceAndPath("parcool", entry.actionPath()));
            if (actionEntry == null) {
                throw new GameTestAssertException("Missing ParCool ActionEntry for " + entry.actionPath());
            }
            if (parkourability.learned(actionEntry)) {
                throw new GameTestAssertException("Fresh player should not have learned " + entry.actionPath());
            }
        }

        if (!parkourability.learned(ParCoolActions.GRAPPLE)) {
            throw new GameTestAssertException("GRAPPLE (needLearning=false) must remain learned");
        }
        if (!parkourability.learned(ParCoolActions.RIDE_ZIPLINE)) {
            throw new GameTestAssertException("RIDE_ZIPLINE (needLearning=false) must remain learned");
        }
        if (!parkourability.learned(ParCoolActions.SUPER_SPRINT)) {
            throw new GameTestAssertException("SUPER_SPRINT (needLearning=false) must remain learned");
        }
        helper.succeed();
    }

    /**
     * With the integration on, native learning is unreachable (UI hidden, unlock cancelled), so
     * switching Runic's action gating off must leave the actions available rather than falling
     * back to ParCool's never-set capability bits.
     */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void actionGatingOffLeavesLearnableActionsAvailable(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevEnabled = cfg.enableParCoolIntegration;
        boolean prevGating = cfg.enableParCoolActionGating;
        try {
            cfg.enableParCoolIntegration = true;
            cfg.enableParCoolActionGating = false;
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_gating_off");
            Parkourability parkourability = Parkourability.get(player);
            assertAllLearnable(parkourability, "enableParCoolActionGating=false");
            if (!RegistryPerks.isDisabled(RegistryPerks.PARCOOL_CRAWL.get())) {
                throw new GameTestAssertException("ParCool perks must report disabled while action gating is off");
            }
            helper.succeed();
        } finally {
            cfg.enableParCoolIntegration = prevEnabled;
            cfg.enableParCoolActionGating = prevGating;
        }
    }

    /** ParCool's own enable_skill_tree = false means "every action is available without learning". */
    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void parcoolSkillTreeSwitchOffMakesActionsFree(GameTestHelper helper) {
        var enableSkillTree = ParCool.getConfig().server().enableSkillTree;
        boolean prev = enableSkillTree.get();
        try {
            enableSkillTree.set(false);
            enableSkillTree.save();
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_tree_off");
            assertAllLearnable(Parkourability.get(player), "ParCool enable_skill_tree=false");
            helper.succeed();
        } finally {
            enableSkillTree.set(prev);
            enableSkillTree.save();
        }
    }

    private static void assertAllLearnable(Parkourability parkourability, String condition) {
        if (parkourability == null) {
            throw new GameTestAssertException("Parkourability attachment missing on ServerPlayer");
        }
        for (ParCoolActionCatalog.Entry entry : ParCoolActionCatalog.all()) {
            var actionEntry = ParCool.getActionRegistry().get(
                    ResourceLocation.fromNamespaceAndPath("parcool", entry.actionPath()));
            if (actionEntry == null || !parkourability.learned(actionEntry)) {
                throw new GameTestAssertException(entry.actionPath() + " must be learned with " + condition);
            }
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void nativeParCoolXpUnlockIsBlocked(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_xp_block");
        Parkourability parkourability = Parkourability.get(player);
        player.experienceLevel = 50;

        parkourability.getCapabilities().unlock(player, ParCoolActions.FAST_RUN);

        if (player.experienceLevel != 50) {
            throw new GameTestAssertException("ParCool native unlock spent XP levels (" + player.experienceLevel + ")");
        }
        if (parkourability.learned(ParCoolActions.FAST_RUN)) {
            throw new GameTestAssertException("ParCool native unlock should not unlock FAST_RUN");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void perkUnlockPrerequisiteEnforcementAndCascadingDisable(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevPrereq = cfg.parcoolEnforceSkillTreePrerequisites;
        try {
            cfg.parcoolEnforceSkillTreePrerequisites = true;

            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_prereqs");
            SkillCapability cap = SkillCapability.get(player);
            Parkourability parkourability = Parkourability.get(player);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);

            Perk crawl = RegistryPerks.PARCOOL_CRAWL.get();
            Perk slide = RegistryPerks.PARCOOL_SLIDE.get();

            // Enabling slide without crawl must be vetoed by PerkToggleEvent.Pre
            boolean cancelled = NeoForge.EVENT_BUS.post(
                    new PerkToggleEvent.Pre(player, slide, 0, 1, false, true)).isCanceled();
            if (!cancelled) {
                throw new GameTestAssertException("Enabling parcool_slide without parcool_crawl should be cancelled");
            }
            if (parkourability.learned(ParCoolActions.SLIDE)) {
                throw new GameTestAssertException("SLIDE should remain locked");
            }

            // Enabling crawl unlocks CRAWL
            boolean crawlCancelled = NeoForge.EVENT_BUS.post(
                    new PerkToggleEvent.Pre(player, crawl, 0, 1, false, true)).isCanceled();
            if (crawlCancelled) {
                throw new GameTestAssertException("Enabling root perk parcool_crawl should not be cancelled");
            }
            cap.setPerkRank(crawl, 1);
            NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, crawl, 0, 1, false, true));
            if (!parkourability.learned(ParCoolActions.CRAWL)) {
                throw new GameTestAssertException("CRAWL should now be learned");
            }

            // Now enabling slide succeeds
            boolean slideCancelled = NeoForge.EVENT_BUS.post(
                    new PerkToggleEvent.Pre(player, slide, 0, 1, false, true)).isCanceled();
            if (slideCancelled) {
                throw new GameTestAssertException("Enabling parcool_slide with parcool_crawl active should succeed");
            }
            cap.setPerkRank(slide, 1);
            NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, slide, 0, 1, false, true));
            if (!parkourability.learned(ParCoolActions.SLIDE)) {
                throw new GameTestAssertException("SLIDE should now be learned");
            }

            // Disabling crawl cascades to slide
            cap.setPerkRank(crawl, 0);
            NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(player, crawl, 1, 0, true, false));
            if (cap.getPerkRank(slide) != 0) {
                throw new GameTestAssertException("Disabling parcool_crawl should cascade and disable parcool_slide");
            }
            if (parkourability.learned(ParCoolActions.CRAWL) || parkourability.learned(ParCoolActions.SLIDE)) {
                throw new GameTestAssertException("Both CRAWL and SLIDE should be locked after cascade");
            }

            // Disabling prerequisite enforcement allows slide without crawl
            cfg.parcoolEnforceSkillTreePrerequisites = false;
            boolean relaxedCancelled = NeoForge.EVENT_BUS.post(
                    new PerkToggleEvent.Pre(player, slide, 0, 1, false, true)).isCanceled();
            if (relaxedCancelled) {
                throw new GameTestAssertException("With prerequisites disabled, parcool_slide should be allowed");
            }
            cap.setPerkRank(slide, 1);
            if (!parkourability.learned(ParCoolActions.SLIDE)) {
                throw new GameTestAssertException("With prerequisites disabled, SLIDE should be learned");
            }

            helper.succeed();
        } finally {
            cfg.parcoolEnforceSkillTreePrerequisites = prevPrereq;
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void parcoolPassivesModifyNativeAttributesAndDisableCleanly(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevEnabled = cfg.enableParCoolIntegration;
        try {
            cfg.enableParCoolIntegration = true;

            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_passives");
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.ENDURANCE.get(), 32);
            cap.setSkillLevel(RegistrySkills.CONSTITUTION.get(), 32);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);

            double baseMaxStamina = player.getAttributeValue(ParCoolAttributes.MAX_STAMINA);
            double baseRecovery = player.getAttributeValue(ParCoolAttributes.STAMINA_RECOVERY);
            double baseFastRun = player.getAttributeValue(ParCoolAttributes.FAST_RUN_SPEED);

            Passive maxStamina = RegistryPassives.PARCOOL_MAX_STAMINA.get();
            Passive recovery = RegistryPassives.PARCOOL_STAMINA_RECOVERY.get();
            Passive fastRun = RegistryPassives.PARCOOL_FAST_RUN_SPEED.get();

            cap.addPassiveLevel(maxStamina, maxStamina.getMaxLevel());
            cap.addPassiveLevel(recovery, recovery.getMaxLevel());
            cap.addPassiveLevel(fastRun, fastRun.getMaxLevel());

            RegistryAttributes.modifierAttributes(player);

            if (player.getAttributeValue(ParCoolAttributes.MAX_STAMINA) <= baseMaxStamina) {
                throw new GameTestAssertException("PARCOOL_MAX_STAMINA did not raise ParCool MAX_STAMINA");
            }
            if (player.getAttributeValue(ParCoolAttributes.STAMINA_RECOVERY) <= baseRecovery) {
                throw new GameTestAssertException("PARCOOL_STAMINA_RECOVERY did not raise ParCool STAMINA_RECOVERY");
            }
            if (player.getAttributeValue(ParCoolAttributes.FAST_RUN_SPEED) <= baseFastRun) {
                throw new GameTestAssertException("PARCOOL_FAST_RUN_SPEED did not raise ParCool FAST_RUN_SPEED");
            }

            // Flipping master toggle off removes passive modifiers and disables ParCool perks
            cfg.enableParCoolIntegration = false;
            RegistryAttributes.modifierAttributes(player);

            if (Math.abs(player.getAttributeValue(ParCoolAttributes.MAX_STAMINA) - baseMaxStamina) > 1e-6) {
                throw new GameTestAssertException("Disabling ParCool integration did not remove MAX_STAMINA modifier");
            }
            if (!RegistryPerks.isDisabled(RegistryPerks.PARCOOL_CRAWL.get())) {
                throw new GameTestAssertException("ParCool perks must report disabled when integration is off");
            }

            helper.succeed();
        } finally {
            cfg.enableParCoolIntegration = prevEnabled;
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void staminaModeSwitchHidesStaminaPassivesWhenNotUsingParCoolStamina(GameTestHelper helper) {
        var staminaType = ParCool.getConfig().server().staminaType;
        String prevType = staminaType.get();
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevEnabled = cfg.enableParCoolIntegration;
        try {
            cfg.enableParCoolIntegration = true;
            Passive maxStamina = RegistryPassives.PARCOOL_MAX_STAMINA.get();
            Passive recovery = RegistryPassives.PARCOOL_STAMINA_RECOVERY.get();
            Passive fastRun = RegistryPassives.PARCOOL_FAST_RUN_SPEED.get();

            staminaType.set("parcool:parcool");
            if (!ParCoolActionBridge.usesParCoolStamina()
                    || RegistryPassives.isDisabled(maxStamina)
                    || RegistryPassives.isHiddenFromUi(recovery)) {
                throw new GameTestAssertException("Stamina passives must remain active/visible with parcool:parcool stamina");
            }

            staminaType.set("parcool:hunger");
            if (ParCoolActionBridge.usesParCoolStamina()
                    || !RegistryPassives.isDisabled(maxStamina)
                    || !RegistryPassives.isHiddenFromUi(maxStamina)
                    || !RegistryPassives.isDisabled(recovery)
                    || !RegistryPassives.isHiddenFromUi(recovery)) {
                throw new GameTestAssertException("Stamina passives must disable and auto-hide under parcool:hunger stamina");
            }
            if (RegistryPassives.isDisabled(fastRun) || RegistryPassives.isHiddenFromUi(fastRun)) {
                throw new GameTestAssertException("PARCOOL_FAST_RUN_SPEED must stay active under non-ParCool stamina modes");
            }
            helper.succeed();
        } finally {
            staminaType.set(prevType);
            cfg.enableParCoolIntegration = prevEnabled;
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void parcoolPerksExemptFromBudgetByDefault(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevCount = cfg.parcoolPerksCountTowardBudget;
        try {
            SkillCapability cap = new SkillCapability();
            cap.setPerkRank(RegistryPerks.PARCOOL_CRAWL.get(), 1);

            cfg.parcoolPerksCountTowardBudget = false;
            if (RegistryPerks.countEnabledPerks(cap) != 0) {
                throw new GameTestAssertException("ParCool perk counted toward budget when parcoolPerksCountTowardBudget=false");
            }

            cfg.parcoolPerksCountTowardBudget = true;
            if (RegistryPerks.countEnabledPerks(cap) != 1) {
                throw new GameTestAssertException("ParCool perk did not count toward budget when parcoolPerksCountTowardBudget=true");
            }

            helper.succeed();
        } finally {
            cfg.parcoolPerksCountTowardBudget = prevCount;
        }
    }
}
