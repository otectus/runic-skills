package com.otectus.runicskills.integration.immersive.apotheosis;

import com.otectus.immersiveapotheosis.api.IPerformanceAssistSource;
import com.otectus.immersiveapotheosis.minigame.Station;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.server.level.ServerPlayer;

/** Practiced Hands: a wider window on every performed Apotheosis station; Immersive Apotheosis clamps it. */
public final class PerformanceAssistAdapter implements IPerformanceAssistSource {
    @Override
    public double windowMultiplier(ServerPlayer player, Station station) {
        if (!ApotheosisPerformanceBootstrap.enabled() || !ImmersivePerks.enabled(RegistryPerks.IMA_PRACTICED_HANDS, player)) return 1.0;
        return 1.0 + HandlerCommonConfig.HANDLER.instance().imaPracticedHandsPercent / 100.0;
    }
}
