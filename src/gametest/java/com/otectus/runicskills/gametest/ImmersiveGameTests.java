package com.otectus.runicskills.gametest;

import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/**
 * Registers the Immersive-dependent GameTests only when their mod is present, so the M0 run never
 * loads a class that names an Immersive type. The foundation test carries no such import and is a
 * plain {@code @GameTestHolder} class that runs in every profile.
 */
@Mod.EventBusSubscriber(modid = "runicskills", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ImmersiveGameTests {
    private static final Map<String, String> TESTS = Map.of(
            "immersive_smithing", "com.otectus.runicskills.gametest.immersive.smithing.SmithingBridgeGameTest",
            "immersive_tanning", "com.otectus.runicskills.gametest.immersive.tanning.TanningBridgeGameTest",
            "immersive_jewelry", "com.otectus.runicskills.gametest.immersive.jewelry.JewelryBridgeGameTest",
            "immersive_enchanting", "com.otectus.runicskills.gametest.immersive.enchanting.EnchantingBridgeGameTest",
            "immersive_apotheosis", "com.otectus.runicskills.gametest.immersive.apotheosis.ApotheosisAssistGameTest");

    private ImmersiveGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        for (Map.Entry<String, String> entry : TESTS.entrySet()) {
            if (!ModList.get().isLoaded(entry.getKey())) continue;
            event.register(Class.forName(entry.getValue()));
        }
    }
}
