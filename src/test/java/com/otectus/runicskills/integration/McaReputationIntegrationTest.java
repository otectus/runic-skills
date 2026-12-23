package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.util.EventListeners;
import dev.otectus.mcareputation.api.McaReputationApi;
import dev.otectus.mcareputation.api.event.ReputationTierChangedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for the NeoForge 1.21.1 MCA: Reputation bridge against the vendored API v2 jar
 * (SE-001 / MR-005 / SE-017).
 */
class McaReputationIntegrationTest {

    @Test
    void apiVersionMatchesNeoForgeMcaReputationApiV2() {
        assertEquals(2, McaReputationIntegration.SUPPORTED_API_VERSION);
        assertEquals(McaReputationApi.getApiVersion(), McaReputationIntegration.SUPPORTED_API_VERSION,
                "NeoForge RunicSkills must match MCAReputation NeoForge API_VERSION (2)");
    }

    @Test
    void tierChangedHandlerMatchesNeoForgeEventContract() throws NoSuchMethodException {
        boolean extendsNeoForgeEvent = false;
        for (Class<?> c = ReputationTierChangedEvent.class; c != null; c = c.getSuperclass()) {
            if ("net.neoforged.bus.api.Event".equals(c.getName())) {
                extendsNeoForgeEvent = true;
                break;
            }
        }
        assertTrue(extendsNeoForgeEvent,
                "NeoForge MCAReputation ReputationTierChangedEvent must extend net.neoforged.bus.api.Event");
        Method handler = McaReputationIntegration.class.getMethod("onTierChanged", ReputationTierChangedEvent.class);
        assertTrue(handler.isAnnotationPresent(SubscribeEvent.class),
                "onTierChanged must carry NeoForge @SubscribeEvent");
        assertTrue(EventListeners.declares(McaReputationIntegration.class, false),
                "EventListeners must recognize McaReputationIntegration's instance listener");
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
