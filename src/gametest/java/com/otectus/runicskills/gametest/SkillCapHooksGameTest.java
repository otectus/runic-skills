package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.progression.LevelCaps;
import com.otectus.runicskills.common.progression.ProgressionHooks;
import com.otectus.runicskills.common.progression.ProgressionService;
import com.otectus.runicskills.common.progression.SkillCapHooks;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.common.SkillLevelUpSP;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToIntBiFunction;
import java.util.function.ToIntFunction;

/**
 * The per-player cap hooks a class layer installs (2.4.0).
 *
 * <p>Every test installs its hook scoped to its own player's UUID, so a parallel test sees the stock
 * answer, and restores the previous hook in a {@code finally} so a failing assertion cannot leave the
 * caps raised for the rest of the run. What is asserted is the enforcement at the real sites — the
 * mutation service and the purchase path — not the hook's own arithmetic.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class SkillCapHooksGameTest {

    private static final String EMPTY = "empty";

    private static Skill strength() {
        Skill skill = RegistrySkills.getSkill("strength");
        if (skill == null) throw new GameTestAssertException("the strength skill is not registered");
        return skill;
    }

    private static SkillCapability capabilityOf(ServerPlayer player) {
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException("player has no skill capability");
        return capability;
    }

    private static void withSkillBonus(UUID owner, Skill skill, int bonus, Runnable body) {
        ToIntBiFunction<Player, Skill> previous = SkillCapHooks.skillCapBonus;
        SkillCapHooks.skillCapBonus = (p, s) -> p.getUUID().equals(owner) && s == skill
                ? bonus : previous.applyAsInt(p, s);
        try {
            body.run();
        } finally {
            SkillCapHooks.skillCapBonus = previous;
        }
    }

    @GameTest(template = EMPTY)
    public static void skillBonusRaisesTheMutationClamp(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "cap_hook_clamp");
        Skill skill = strength();
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;

        ProgressionService.Outcome stock =
                ProgressionService.setSkillLevel(player, skill, cap + 5, ProgressionService.Cause.COMMAND);
        if (stock.current() != cap) {
            throw new GameTestAssertException("without a hook the clamp should stop at " + cap
                    + ", got " + stock.current());
        }

        withSkillBonus(player.getUUID(), skill, 8, () -> {
            if (SkillCapHooks.skillCap(player, skill) != cap + 8) {
                throw new GameTestAssertException("skillCap did not add the installed bonus");
            }
            ProgressionService.Outcome raised =
                    ProgressionService.setSkillLevel(player, skill, cap + 20, ProgressionService.Cause.COMMAND);
            if (raised.current() != cap + 8) {
                throw new GameTestAssertException("with a +8 bonus the clamp should stop at " + (cap + 8)
                        + ", got " + raised.current());
            }
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void skillBonusLetsAPurchasePassTheConfiguredCap(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "cap_hook_purchase");
        Skill skill = strength();
        SkillCapability capability = capabilityOf(player);
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        capability.setSkillLevel(skill, cap);
        player.giveExperiencePoints(1_000_000);

        SkillLevelUpSP.applyPurchase(player, skill);
        if (capability.getSkillLevel(skill) != cap) {
            throw new GameTestAssertException("a purchase at the configured cap went through without a bonus");
        }

        withSkillBonus(player.getUUID(), skill, 8, () -> {
            SkillLevelUpSP.applyPurchase(player, skill);
            if (capability.getSkillLevel(skill) != cap + 1) {
                throw new GameTestAssertException("with a +8 bonus a purchase at " + cap
                        + " should reach " + (cap + 1) + ", got " + capability.getSkillLevel(skill));
            }
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void globalBonusExtendsTheBudgetAndClassBypassesIt(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "cap_hook_global");
        SkillCapability capability = capabilityOf(player);
        Skill skill = strength();
        int budget = LevelCaps.global();
        int perSkill = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;

        // Fill the budget exactly, leaving strength below its own cap so only the budget binds.
        int remaining = budget;
        for (Skill each : RegistrySkills.getCachedValues()) capability.setSkillLevel(each, 1);
        remaining -= RegistrySkills.getCachedValues().size();
        for (Skill each : RegistrySkills.getCachedValues()) {
            if (each == skill) continue;
            int add = Math.min(perSkill - 1, remaining);
            capability.setSkillLevel(each, 1 + add);
            remaining -= add;
        }
        int strengthLevel = 1 + Math.min(perSkill - 2, remaining);
        capability.setSkillLevel(skill, strengthLevel);
        if (capability.getGlobalLevel() != budget || strengthLevel >= perSkill) {
            // The configured budget is larger than ten full skills can fill; nothing to test here.
            helper.succeed();
            return;
        }

        ProgressionService.Outcome refused =
                ProgressionService.setSkillLevel(player, skill, strengthLevel + 1, ProgressionService.Cause.PURCHASE);
        if (refused.denial() != ProgressionService.Denial.GLOBAL_CAP) {
            throw new GameTestAssertException("a purchase past a full budget was not refused: " + refused.denial());
        }

        ProgressionService.Outcome classGrant =
                ProgressionService.setSkillLevel(player, skill, strengthLevel + 1, ProgressionService.Cause.CLASS);
        if (!classGrant.changed()) {
            throw new GameTestAssertException("Cause.CLASS must bypass the global budget like COMMAND, got "
                    + classGrant.denial());
        }
        capability.setSkillLevel(skill, strengthLevel);

        ToIntFunction<Player> previous = SkillCapHooks.globalCapBonus;
        UUID owner = player.getUUID();
        SkillCapHooks.globalCapBonus = p -> p.getUUID().equals(owner) ? 14 : previous.applyAsInt(p);
        try {
            if (SkillCapHooks.globalCap(player) != budget + 14) {
                throw new GameTestAssertException("globalCap did not add the installed bonus");
            }
            ProgressionService.Outcome allowed =
                    ProgressionService.setSkillLevel(player, skill, strengthLevel + 1, ProgressionService.Cause.PURCHASE);
            if (!allowed.changed()) {
                throw new GameTestAssertException("a +14 global bonus did not admit one more purchase: "
                        + allowed.denial());
            }
        } finally {
            SkillCapHooks.globalCapBonus = previous;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void earnedAdjustmentIsSubtractedFromTheBudgetLevel(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "cap_hook_earned");
        SkillCapability capability = capabilityOf(player);
        capability.setSkillLevel(strength(), 20);
        int before = capability.getEarnedGlobalLevelForPerkBudget();

        ToIntFunction<Player> previous = SkillCapHooks.earnedLevelAdjust;
        UUID owner = player.getUUID();
        SkillCapHooks.earnedLevelAdjust = p -> p.getUUID().equals(owner) ? 7 : previous.applyAsInt(p);
        try {
            int after = capability.getEarnedGlobalLevelForPerkBudget();
            if (after != Math.max(0, before - 7)) {
                throw new GameTestAssertException("earned level should drop by 7: " + before + " -> " + after);
            }
        } finally {
            SkillCapHooks.earnedLevelAdjust = previous;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void levelUpDiscountLowersThePrice(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "cap_hook_discount");
        Skill skill = strength();
        int level = 20;
        int full = SkillLevelUpSP.requiredPoints(player, skill, level);

        ToDoubleBiFunction<Player, Skill> previous = ProgressionHooks.levelUpDiscount;
        UUID owner = player.getUUID();
        ProgressionHooks.levelUpDiscount = (p, s) -> p.getUUID().equals(owner) && s == skill
                ? 0.5 : previous.applyAsDouble(p, s);
        try {
            int discounted = SkillLevelUpSP.requiredPoints(player, skill, level);
            int floor = HandlerCommonConfig.HANDLER.instance().skillLevelUpMinCost;
            int expected = Math.max(floor, (int) Math.ceil(full * 0.5));
            if (discounted != expected) {
                throw new GameTestAssertException("a 50% discount priced " + full + " as " + discounted
                        + ", expected " + expected);
            }
        } finally {
            ProgressionHooks.levelUpDiscount = previous;
        }
        helper.succeed();
    }
}
