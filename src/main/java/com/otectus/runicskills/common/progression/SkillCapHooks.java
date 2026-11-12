package com.otectus.runicskills.common.progression;

import com.otectus.runicskills.common.util.CapabilityBounds;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.function.Supplier;
import java.util.function.ToIntBiFunction;
import java.util.function.ToIntFunction;

/**
 * Per-player extensions of the configured level caps, installed by an addon.
 *
 * <p>Every cap in this mod used to be one number for everybody: {@code skillMaxLevel} per skill and
 * the global budget from {@link LevelCaps}. A class layer (RunicClasses) raises two skills' caps for
 * its members and grants free starting levels that must not eat into the purchasable budget, so the
 * sites that enforce or display a cap ask here instead of reading the configuration directly.
 *
 * <p>The shape is {@link ProgressionHooks}': volatile static functions with no-op defaults that an
 * optional mod replaces at construction, so this mod never names the addon and an install without it
 * behaves exactly as before. Each hook is read on hot paths (the purchase packet, the Skills screen
 * every frame, the perk budget), so an installed hook must be O(1).
 *
 * <p><b>What does not move.</b> Power tier gates and the integration requirements scaled by
 * {@code ScaledRequirement} stay on the configured cap: they describe how far into a skill a reward
 * sits for everybody, and a raised cap must not slow its holder's own ladder.
 *
 * <p><b>Fail open to the configuration.</b> A hook that throws is reported once and treated as
 * returning 0, so a broken addon degrades to stock caps rather than to a server that refuses every
 * level-up.
 */
public final class SkillCapHooks {

    private SkillCapHooks() {}

    /** Extra per-skill cap for this player. {@code 0} is no change; negatives are ignored. */
    public static volatile ToIntBiFunction<Player, Skill> skillCapBonus = (player, skill) -> 0;

    /** Extra global budget for this player, e.g. free levels an addon granted outside the budget. */
    public static volatile ToIntFunction<Player> globalCapBonus = player -> 0;

    /**
     * Levels to subtract from the player's <em>earned</em> global level before it scales the
     * optional perk budget and the Power Point budget. An addon that grants free levels reports
     * them here so the grant does not also accelerate those budgets.
     */
    public static volatile ToIntFunction<Player> earnedLevelAdjust = player -> 0;

    /**
     * The local player, for common code that renders on the client without one in hand (the rank
     * band and locked icon of a skill). Installed by the client at setup; {@code null} on a server.
     */
    public static volatile Supplier<Player> localPlayer = () -> null;

    /** The configured per-skill cap plus this player's bonus, clamped to the storage ceiling. */
    public static int skillCap(@Nullable Player player, @Nullable Skill skill) {
        int base = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        if (player == null || skill == null) return base;
        int bonus = bonusOf(player, skill);
        if (bonus <= 0) return base;
        return CapabilityBounds.clampSkillLevelTo(CapabilityBounds.addSaturating(base, bonus),
                CapabilityBounds.MAX_SKILL_LEVEL);
    }

    /** {@link #skillCap} for the local player, or the configured cap when there is none. */
    public static int localSkillCap(@Nullable Skill skill) {
        Player player;
        try {
            player = localPlayer.get();
        } catch (RuntimeException | LinkageError t) {
            player = null;
        }
        return skillCap(player, skill);
    }

    /** The effective global budget for this player: {@link LevelCaps#global()} plus the bonus. */
    public static int globalCap(@Nullable Player player) {
        int base = LevelCaps.global();
        if (player == null) return base;
        int bonus;
        try {
            bonus = globalCapBonus.applyAsInt(player);
        } catch (RuntimeException | LinkageError t) {
            LogOnce.errorOnce("skill-cap-hook-global",
                    "Runic Skills global-cap hook failed; using the configured budget.", t);
            bonus = 0;
        }
        return bonus <= 0 ? base : CapabilityBounds.addSaturating(base, bonus);
    }

    /** Levels the earned-level budgets should not count for this player; never negative. */
    public static int earnedLevelAdjustment(@Nullable Player player) {
        if (player == null) return 0;
        try {
            return Math.max(0, earnedLevelAdjust.applyAsInt(player));
        } catch (RuntimeException | LinkageError t) {
            LogOnce.errorOnce("skill-cap-hook-earned",
                    "Runic Skills earned-level hook failed; counting every level as earned.", t);
            return 0;
        }
    }

    private static int bonusOf(Player player, Skill skill) {
        try {
            return skillCapBonus.applyAsInt(player, skill);
        } catch (RuntimeException | LinkageError t) {
            LogOnce.errorOnce("skill-cap-hook-skill",
                    "Runic Skills per-skill cap hook failed; using the configured cap.", t);
            return 0;
        }
    }
}
