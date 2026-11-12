package com.otectus.runicskills.integration.immersive.apotheosis;

import com.otectus.immersiveapotheosis.api.ImmersiveApotheosisAPI;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.List;

/**
 * Everything this mod does about Immersive Apotheosis: one assistance source on the performed
 * stations. Runic Skills' own Apotheosis gates and perks (sockets, affix gear, salvage, reforging) are
 * untouched and keep working on performed stations; Immersive Apotheosis 1.1.0 routes performed
 * salvage through the same {@code giveItem} an instant salvage uses, so Runic Salvager sees both.
 */
public final class ApotheosisPerformanceBootstrap {
    static final String MOD_ID = ImmersivePresence.APOTHEOSIS;

    private static final List<ImmersiveSeams.Seam> SEAMS = List.of(ImmersiveSeams.Seam.APOTHEOSIS_ASSIST);

    public ApotheosisPerformanceBootstrap() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveCompatibilityStatus.publish(MOD_ID, cfg.enableImmersiveApotheosisIntegration
                ? ImmersiveCompatibilityStatus.State.ACTIVE : ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG, SEAMS, "");
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().enableImmersiveApotheosisIntegration;
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.APOTHEOSIS_ASSIST)) {
                ImmersiveApotheosisAPI.registerAssistSource(new PerformanceAssistAdapter());
                RunicSkills.getLOGGER().debug("[Runic Skills] Immersive Apotheosis assist source registered");
            }
        });
    }
}
