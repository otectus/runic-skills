package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.actions.EnchantingLoreOutcome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArsAndLoreOutcomeMathTest {

    @Test
    void arsTierFloorsRespectNoviceWhileGatingTier2AndTier3() {
        assertEquals(4, ArsNouveauIntegration.requiredMagicLevel(1, 1, 4, 1.5));
        assertEquals(7, ArsNouveauIntegration.requiredMagicLevel(3, 1, 4, 1.5));
        assertEquals(12, ArsNouveauIntegration.requiredMagicLevel(1, 2, 4, 1.5));
        assertEquals(12, ArsNouveauIntegration.requiredMagicLevel(3, 2, 4, 1.5));
        assertEquals(22, ArsNouveauIntegration.requiredMagicLevel(1, 3, 4, 1.5));
        assertEquals(22, ArsNouveauIntegration.requiredMagicLevel(5, 3, 4, 1.5));
    }

    @Test
    void elderKnowledgePointsRefundsFractionNeverExceedingChargedXp() {
        assertEquals(0, EnchantingLoreOutcome.computeRefundedXpPoints(0, 15));
        assertEquals(0, EnchantingLoreOutcome.computeRefundedXpPoints(100, 0));
        assertEquals(15, EnchantingLoreOutcome.computeRefundedXpPoints(100, 15));
        assertEquals(20, EnchantingLoreOutcome.computeRefundedXpPoints(135, 15));
        assertEquals(50, EnchantingLoreOutcome.computeRefundedXpPoints(50, 150));
    }
}
