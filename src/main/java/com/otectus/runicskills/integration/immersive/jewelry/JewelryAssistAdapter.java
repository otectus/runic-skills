package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.integration.IJewelryAssistSource;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.server.level.ServerPlayer;

/** Careful Facets: easier cutting and setting for a steady hand; Immersive Jewelry floors the total. */
public final class JewelryAssistAdapter implements IJewelryAssistSource {
    @Override
    public double difficultyMultiplier(ServerPlayer player, Kind kind) {
        if (!JewelryBootstrap.enabled() || !ImmersivePerks.enabled(RegistryPerks.IMJ_CAREFUL_FACETS, player)) return 1.0;
        return 1.0 - HandlerCommonConfig.HANDLER.instance().imjCarefulFacetsPercent / 100.0;
    }
}
