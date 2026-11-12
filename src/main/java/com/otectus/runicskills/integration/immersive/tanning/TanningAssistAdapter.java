package com.otectus.runicskills.integration.immersive.tanning;

import com.otectus.immersivetanning.api.ITanningAssistSource;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import net.minecraft.server.level.ServerPlayer;

/** Sure Hand, and the Tanner's Rhythm window, on Immersive Tanning's fleshing-time seam. */
public final class TanningAssistAdapter implements ITanningAssistSource {
    /** Tanner's Rhythm: fleshing time while the window is open. */
    static final double RHYTHM_TIME_MULTIPLIER = 1.25;

    @Override
    public double fleshingTimeMultiplier(ServerPlayer player) {
        if (!TanningBootstrap.enabled()) return 1.0;
        double multiplier = 1.0;
        if (ImmersivePerks.enabled(RegistryPerks.IMT_SURE_HAND, player)) {
            multiplier *= 1.0 + HandlerCommonConfig.HANDLER.instance().imtSureHandPercent / 100.0;
        }
        if (ImmersivePowers.windowOpen(player, RegistryPowers.IMT_TANNERS_RHYTHM)) multiplier *= RHYTHM_TIME_MULTIPLIER;
        return multiplier;
    }
}
