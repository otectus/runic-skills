package com.otectus.runicskills.gametest;

import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/** Keep optional Scorched Guns types out of the default GameTest runtime. */
@EventBusSubscriber(modid = "runicskills")
public final class ScorchedGunsGameTests {
    private ScorchedGunsGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        if (!ModList.get().isLoaded("scguns")) return;
        event.register(Class.forName("com.otectus.runicskills.gametest.scguns.ScorchedGunFireGameTest"));
    }
}
