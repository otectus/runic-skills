package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/** Optional API test classes must never load on the baseline server. */
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class ArsIntegrationGameTests {
    private ArsIntegrationGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (!ModList.get().isLoaded("ars_nouveau") || !ModList.get().isLoaded("irons_spellbooks")) return;
        try {
            event.register(Class.forName("com.otectus.runicskills.gametest.ars.ArsPaidCastGameTest"));
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Ars paid-cast test class is missing", e);
        }
    }
}
