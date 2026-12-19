package com.otectus.runicskills.validation;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
/**
 * Opt-in live check of the Scorched Guns integration: a real client on a real dedicated server,
 * firing through Scorched Guns' own client input path. Runs only under
 * {@code -Drunicskills.gunLiveValidation=true}; the driver is a separate class so no Scorched Guns
 * type is resolved in any other validation profile.
 */
@EventBusSubscriber(modid = "runicskills_validation", value = Dist.CLIENT)
public final class ScorchedGunsLiveChecks {
    private ScorchedGunsLiveChecks() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("runicskills.gunLiveValidation")) return;
        ScorchedGunsLiveDriver.tick();
    }
}
