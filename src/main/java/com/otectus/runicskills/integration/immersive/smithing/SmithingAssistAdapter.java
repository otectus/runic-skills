package com.otectus.runicskills.integration.immersive.smithing;

import com.otectus.immersivesmithing.api.ISmithingAssistSource;
import com.otectus.immersivesmithing.api.SmithingStation;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.server.level.ServerPlayer;

/** Steady Hammer: more forge and anvil time for a practised smith; Immersive Smithing clamps the total. */
public final class SmithingAssistAdapter implements ISmithingAssistSource {
    @Override
    public double timeMultiplier(ServerPlayer smith, SmithingStation station) {
        if (!SmithingBootstrap.enabled() || !ImmersivePerks.enabled(RegistryPerks.IMS_STEADY_HAMMER, smith)) return 1.0;
        return 1.0 + HandlerCommonConfig.HANDLER.instance().imsSteadyHammerPercent / 100.0;
    }
}
