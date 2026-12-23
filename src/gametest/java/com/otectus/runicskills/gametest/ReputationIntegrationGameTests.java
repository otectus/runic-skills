package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** Optional API test classes must never load on the baseline server. */
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class ReputationIntegrationGameTests {
    private ReputationIntegrationGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (!ModList.get().isLoaded("mcareputation")) return;
        try {
            event.register(Class.forName("com.otectus.runicskills.gametest.reputation.McaReputationBridgeGameTest"));
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MCA: Reputation bridge test class is missing", e);
        }
    }
}
