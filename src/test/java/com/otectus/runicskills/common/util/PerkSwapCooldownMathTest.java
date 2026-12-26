package com.otectus.runicskills.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PerkSwapCooldownMathTest {

    @Test
    void ceilingSecondsRoundingHandlesBoundariesCleanly() {
        assertEquals(0, PerkSwapCooldownMath.remainingSecondsCeil(-5));
        assertEquals(0, PerkSwapCooldownMath.remainingSecondsCeil(0));
        assertEquals(1, PerkSwapCooldownMath.remainingSecondsCeil(1));
        assertEquals(1, PerkSwapCooldownMath.remainingSecondsCeil(19));
        assertEquals(1, PerkSwapCooldownMath.remainingSecondsCeil(20));
        assertEquals(2, PerkSwapCooldownMath.remainingSecondsCeil(21));
        assertEquals(60, PerkSwapCooldownMath.remainingSecondsCeil(1200));
        assertEquals(3600, PerkSwapCooldownMath.remainingSecondsCeil(72_000));
    }

    @Test
    void configuredBoundsAndLiveReloadClampingBehavePredictably() {
        assertEquals(0, PerkSwapCooldownMath.clampConfiguredTicks(-10));
        assertEquals(0, PerkSwapCooldownMath.clampConfiguredTicks(0));
        assertEquals(1200, PerkSwapCooldownMath.clampConfiguredTicks(1200));
        assertEquals(72_000, PerkSwapCooldownMath.clampConfiguredTicks(99_999));

        // Live reload to zero immediately clears effective cooldown
        assertEquals(0, PerkSwapCooldownMath.effectiveRemainingTicks(900, 0));
        // Live reload to lower nonzero immediately caps effective remaining ticks
        assertEquals(200, PerkSwapCooldownMath.effectiveRemainingTicks(900, 200));
        // Normal countdown below cap is preserved verbatim
        assertEquals(45, PerkSwapCooldownMath.effectiveRemainingTicks(45, 1200));
    }

    @Test
    void onlyZeroToPositiveEnableTransitionsAreBlockedOrStartCooldown() {
        // Default 0: never blocks, never starts
        assertFalse(PerkSwapCooldownMath.blocksTransition(0, 1, 0, 500));
        assertFalse(PerkSwapCooldownMath.startsCooldownOnCommit(0, 1, 0));

        // 0 -> 1 with active cooldown blocks; at boundary 0 does not block and starts new cooldown
        assertTrue(PerkSwapCooldownMath.blocksTransition(0, 1, 1200, 1));
        assertFalse(PerkSwapCooldownMath.blocksTransition(0, 1, 1200, 0));
        assertTrue(PerkSwapCooldownMath.startsCooldownOnCommit(0, 1, 1200));

        // Rank-up (1 -> 2, 2 -> 3) bypasses cooldown and does not start/reset it
        assertFalse(PerkSwapCooldownMath.blocksTransition(1, 2, 1200, 800));
        assertFalse(PerkSwapCooldownMath.startsCooldownOnCommit(1, 2, 1200));

        // Disable (1 -> 0, 3 -> 0) bypasses cooldown and does not start it
        assertFalse(PerkSwapCooldownMath.blocksTransition(1, 0, 1200, 1200));
        assertFalse(PerkSwapCooldownMath.startsCooldownOnCommit(1, 0, 1200));
    }
}
