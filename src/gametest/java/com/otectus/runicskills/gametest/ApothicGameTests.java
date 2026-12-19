package com.otectus.runicskills.gametest;

import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/** Optional real-attribute regressions, without loading the dependency in an absence profile. */
@EventBusSubscriber(modid = "runicskills")
public final class ApothicGameTests {
    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        if (ModList.get().isLoaded("apothic_attributes")) {
            event.register(Class.forName("com.otectus.runicskills.gametest.apothic.ApothicDelegationGameTest"));
        }
    }
}
