package com.otectus.runicskills.gametest;

import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/** Keep optional spell classes out of the absence-profile classloader. */
@EventBusSubscriber(modid = "runicskills")
public final class IronsGameTests {
    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            event.register(Class.forName("com.otectus.runicskills.gametest.irons.SpellPowerGameTest"));
            event.register(Class.forName("com.otectus.runicskills.gametest.irons.SchoolPowerStabilizationGameTest"));
            event.register(Class.forName("com.otectus.runicskills.gametest.irons.SpellGateGameTest"));
        }
    }
}
