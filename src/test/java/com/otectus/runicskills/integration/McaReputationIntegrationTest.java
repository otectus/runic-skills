package com.otectus.runicskills.integration;

import dev.otectus.mcareputation.api.McaReputationApi;
import dev.otectus.mcareputation.api.event.ReputationTierChangedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for the Forge 1.20.1 MCA: Reputation bridge against the vendored API v1 jar.
 */
class McaReputationIntegrationTest {

    @Test
    void apiVersionMatchesForgeMcaReputationApiV1() {
        assertEquals(1, McaReputationIntegration.SUPPORTED_API_VERSION);
        assertEquals(McaReputationApi.getApiVersion(), McaReputationIntegration.SUPPORTED_API_VERSION,
                "Forge RunicSkills must match MCAReputation Forge API_VERSION (1)");
    }

    @Test
    void tierChangedHandlerMatchesForgeEventContract() throws NoSuchMethodException {
        assertTrue(Event.class.isAssignableFrom(ReputationTierChangedEvent.class),
                "Forge MCAReputation ReputationTierChangedEvent must extend Forge Event");
        Method handler = McaReputationIntegration.class.getMethod("onTierChanged", ReputationTierChangedEvent.class);
        assertTrue(handler.isAnnotationPresent(SubscribeEvent.class),
                "onTierChanged must carry Forge @SubscribeEvent");
    }

    @Test
    void selectTierIndexPrefersDirectMatchAndFallsBackToScoreIndex() {
        assertEquals(2, McaReputationIntegration.selectTierIndex(2, 5));
        assertEquals(3, McaReputationIntegration.selectTierIndex(-1, 3),
                "missing/renamed tier id should fall back to the active ladder's score rung");
        assertEquals(-1, McaReputationIntegration.selectTierIndex(-1, -1));
        assertEquals(-1, McaReputationIntegration.tierIndexFromSnapshot(null));
    }
}
