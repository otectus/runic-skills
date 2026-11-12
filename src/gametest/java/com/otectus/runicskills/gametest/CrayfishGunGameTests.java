package com.otectus.runicskills.gametest;

import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Keep optional MrCrayfish's Gun Mod types out of the default GameTest runtime. */
@Mod.EventBusSubscriber(modid = "runicskills", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CrayfishGunGameTests {
    private CrayfishGunGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        if (!ModList.get().isLoaded("cgm")) return;
        event.register(Class.forName("com.otectus.runicskills.gametest.cgm.CrayfishGunFireGameTest"));
    }
}
