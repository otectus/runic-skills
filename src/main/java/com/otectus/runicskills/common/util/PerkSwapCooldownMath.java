package com.otectus.runicskills.common.util;

/**
 * Pure server/client math and transition predicates for {@code perkSwapCooldownTicks}.
 *
 * <p>Kept free of Minecraft types so boundary rounding, rank-up/disable exemptions, budget-exempt
 * parkour perk behavior, and live config-reload clamping are directly unit-testable.
 */
public final class PerkSwapCooldownMath {

    public static final int TICKS_PER_SECOND = 20;
    public static final int MAX_CONFIGURED_TICKS = 72_000;

    private PerkSwapCooldownMath() {
    }

    /** Clamps configured ticks to the documented {@code [0, 72000]} range. */
    public static int clampConfiguredTicks(int configuredTicks) {
        if (configuredTicks <= 0) return 0;
        return Math.min(configuredTicks, MAX_CONFIGURED_TICKS);
    }

    /**
     * Effective remaining ticks under the configuration currently in force.
     *
     * <p>If {@code perkSwapCooldownTicks} is reloaded to {@code 0} or to a lower positive bound,
     * any larger pre-reload timer is capped immediately rather than displaying or enforcing stale
     * pre-reload duration.
     */
    public static int effectiveRemainingTicks(int rawRemainingTicks, int configuredTicks) {
        int cap = clampConfiguredTicks(configuredTicks);
        if (cap <= 0 || rawRemainingTicks <= 0) return 0;
        return Math.min(rawRemainingTicks, cap);
    }

    /**
     * Rounds positive remaining ticks up to whole seconds ({@code 1..20 -> 1s}, {@code 1200 -> 60s})
     * so an active sub-second cooldown never renders as {@code 0s}.
     */
    public static int remainingSecondsCeil(int remainingTicks) {
        if (remainingTicks <= 0) return 0;
        return (remainingTicks + (TICKS_PER_SECOND - 1)) / TICKS_PER_SECOND;
    }

    /**
     * True when the swap cooldown blocks a requested transition.
     *
     * <p>Only enabling from rank {@code 0} to {@code >= 1} is gated; rank-ups ({@code 1 -> 2}) and
     * disables ({@code >= 1 -> 0}) always bypass the swap cooldown. Budget exemption (e.g. ParCool
     * perks when {@code parcoolPerksCountTowardBudget=false}) does NOT exempt from swap cooldown.
     */
    public static boolean blocksTransition(int currentRank, int targetRank,
                                           int configuredTicks, int rawRemainingTicks) {
        if (currentRank != 0 || targetRank < 1) return false;
        return effectiveRemainingTicks(rawRemainingTicks, configuredTicks) > 0;
    }

    /** True when committing {@code currentRank -> targetRank} starts a new swap cooldown. */
    public static boolean startsCooldownOnCommit(int currentRank, int targetRank, int configuredTicks) {
        return currentRank == 0 && targetRank >= 1 && clampConfiguredTicks(configuredTicks) > 0;
    }
}
