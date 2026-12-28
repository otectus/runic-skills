package com.otectus.runicskills.integration.tide;

import com.otectus.runicskills.integration.HandsOnFishingPresence;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contracts for Hands-On Fishing ↔ Tide bridge math, rod preparation gating, and standalone
 * Tide absence safety (no Minecraft registry bootstrap required).
 */
class HandsOnTideBridgeTest {

    @Test
    void rodPreparationPermitsSneakOnlyWhenIdleOnHandsOnRod() {
        ResourceLocation handsOnRod = new ResourceLocation("handson_fishing", "rod");
        assertTrue(HandsOnTideBridge.isRodPreparationAllowed(handsOnRod, true, false),
                "Sneak+Right-Click with handson_fishing:rod when not fishing must be permitted to open RodStation");
        assertFalse(HandsOnTideBridge.isRodPreparationAllowed(handsOnRod, false, false),
                "Normal Right-Click casting must remain blocked below skill threshold");
        assertFalse(HandsOnTideBridge.isRodPreparationAllowed(handsOnRod, true, true),
                "Sneak+Right-Click while a line is already cast must not bypass the rod gate");
        assertFalse(HandsOnTideBridge.isRodPreparationAllowed(new ResourceLocation("minecraft", "fishing_rod"), true, false),
                "Vanilla fishing rod must not receive Hands-On rod-preparation bypass");
        assertFalse(HandsOnTideBridge.isRodPreparationAllowed(new ResourceLocation("tide", "iron_fishing_rod"), true, false),
                "Tide fishing rods must not receive Hands-On rod-preparation bypass");
        assertFalse(HandsOnTideBridge.isRodPreparationAllowed(null, true, false));
    }

    @Test
    void waitReductionHonorsSharedCapAndSixTickFloor() {
        assertEquals(170, HandsOnTideBridge.adjustedWaitTicks(200, 0.15));
        assertEquals(150, HandsOnTideBridge.adjustedWaitTicks(200, 0.25));
        assertEquals(150, HandsOnTideBridge.adjustedWaitTicks(200, 0.60),
                "Combined cast-preparation bonuses must stay capped at 25%");
        assertEquals(6, HandsOnTideBridge.adjustedWaitTicks(7, 0.25),
                "Prepared waits must never drop below the 6-tick floor");
        assertEquals(5, HandsOnTideBridge.adjustedWaitTicks(5, 0.25),
                "Waits already below 6 ticks must be left untouched");
        assertEquals(200, HandsOnTideBridge.adjustedWaitTicks(200, 0.0));
    }

    @Test
    void fightEscapeScaleIsMonotonicAndBounded() {
        assertEquals(1.0, HandsOnTideBridge.fightEscapeScale(0.0), 1e-6);
        assertEquals(1.0, HandsOnTideBridge.fightEscapeScale(-0.05), 1e-6);
        assertEquals(1.0, HandsOnTideBridge.fightEscapeScale(Double.NaN), 1e-6);
        double emberBonus = HandsOnTideBridge.fightEscapeScale(0.02);
        double sureLineMax = HandsOnTideBridge.fightEscapeScale(0.06);
        assertTrue(emberBonus < 1.0 && emberBonus > sureLineMax,
                "Higher window bonus must produce gentler escape/tear scaling");
        assertEquals(sureLineMax, HandsOnTideBridge.fightEscapeScale(0.50), 1e-6,
                "Fight forgiveness must stay bounded above 0.75");
        assertTrue(sureLineMax >= 0.75);
    }

    @Test
    void mediaMapToCanonicalTideIdentifiers() {
        assertEquals("tide:water", HandsOnTideBridge.resolveMedium(false, false));
        assertEquals("tide:lava", HandsOnTideBridge.resolveMedium(true, false));
        assertEquals("tide:void", HandsOnTideBridge.resolveMedium(false, true));
        assertEquals("tide:lava", HandsOnTideBridge.resolveMedium(true, true));
    }

    @Test
    void standaloneAbsenceLeavesHandsOnProbeInert() {
        assertEquals(HandsOnFishingPresence.Profile.ABSENT, HandsOnFishingPresence.profile());
        assertFalse(HandsOnFishingPresence.isVerified());
        assertFalse(HandsOnFishingPresence.ownsRodDurability());
    }
}
