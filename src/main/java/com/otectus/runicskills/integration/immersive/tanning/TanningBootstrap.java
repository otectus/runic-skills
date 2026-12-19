package com.otectus.runicskills.integration.immersive.tanning;

import com.otectus.immersivetanning.api.ImmersiveTanningAPI;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.List;

/**
 * Everything this mod does about Immersive Tanning. Same shape and reasoning as
 * {@code SmithingBootstrap}; the two events are 1.1.0 seams, so on a 1.0.0 install the bridge is not
 * even registered and the status row says why the tannery pays nothing.
 */
public final class TanningBootstrap {
    static final String MOD_ID = ImmersivePresence.TANNING;

    private static final List<ImmersiveSeams.Seam> SEAMS = List.of(
            ImmersiveSeams.Seam.TANNING_FLESHED_EVENT, ImmersiveSeams.Seam.TANNING_STITCHED_EVENT,
            ImmersiveSeams.Seam.TANNING_RECIPE_GATE, ImmersiveSeams.Seam.TANNING_ASSIST);

    public TanningBootstrap() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveCompatibilityStatus.publish(MOD_ID, cfg.enableImmersiveTanningIntegration
                ? ImmersiveCompatibilityStatus.State.ACTIVE : ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG, SEAMS, "");
        // The bridge's subscribers name the event classes, so it is only registered when they exist.
        if (ImmersiveSeams.available(ImmersiveSeams.Seam.TANNING_FLESHED_EVENT)
                && ImmersiveSeams.available(ImmersiveSeams.Seam.TANNING_STITCHED_EVENT)) {
            MinecraftForge.EVENT_BUS.register(new TanningCraftBridge());
        }
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().enableImmersiveTanningIntegration;
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.TANNING_RECIPE_GATE)) {
                ImmersiveTanningAPI.registerRecipeGate(new TanningGateAdapter());
            }
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.TANNING_ASSIST)) {
                ImmersiveTanningAPI.registerAssistSource(new TanningAssistAdapter());
            }
            RunicSkills.getLOGGER().debug("[Runic Skills] Immersive Tanning hooks registered");
        });
    }
}
