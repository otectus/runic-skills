package com.otectus.runicskills.validation;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Opt-in live check of the Scorched Guns integration: a real client on a real dedicated server,
 * firing through Scorched Guns' own client input path. Runs only under
 * {@code -Drunicskills.gunLiveValidation=true}; the driver is a separate class so no Scorched Guns
 * type is resolved in any other validation profile.
 */
@Mod.EventBusSubscriber(modid = "runicskills_validation", value = Dist.CLIENT)
public final class ScorchedGunsLiveChecks {
    private ScorchedGunsLiveChecks() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("runicskills.gunLiveValidation")) return;
        ScorchedGunsLiveDriver.tick();
    }
}
