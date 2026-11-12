package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.ImmersiveJewelryAPI;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.List;

/**
 * Everything this mod does about Immersive Jewelry. Same shape as {@code SmithingBootstrap}. The
 * stack-aware requirement resolver is registered here rather than in the registry's static
 * initialiser because it reads {@code JewelryData}, an Immersive Jewelry record.
 */
public final class JewelryBootstrap {
    static final String MOD_ID = ImmersivePresence.JEWELRY;

    private static final List<ImmersiveSeams.Seam> SEAMS = List.of(
            ImmersiveSeams.Seam.JEWELRY_CRAFTED_EVENT, ImmersiveSeams.Seam.JEWELRY_CUT_EVENT_SETTABLE,
            ImmersiveSeams.Seam.JEWELRY_CRAFT_GATE, ImmersiveSeams.Seam.JEWELRY_WEAR_GATE, ImmersiveSeams.Seam.JEWELRY_ASSIST);

    public JewelryBootstrap() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveCompatibilityStatus.publish(MOD_ID, cfg.enableImmersiveJewelryIntegration
                ? ImmersiveCompatibilityStatus.State.ACTIVE : ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG, SEAMS, "");
        LockProviderRegistry.registerStackProvider(new ImmersiveJewelryRequirementResolver());
        MinecraftForge.EVENT_BUS.register(new JewelryCraftBridge());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().enableImmersiveJewelryIntegration;
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.JEWELRY_CRAFT_GATE)) {
                ImmersiveJewelryAPI.registerCraftGate(new JewelryGateAdapter());
            }
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.JEWELRY_WEAR_GATE)) {
                ImmersiveJewelryAPI.registerWearGate(new JewelryWearGate());
            }
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.JEWELRY_ASSIST)) {
                ImmersiveJewelryAPI.registerAssistSource(new JewelryAssistAdapter());
            }
            RunicSkills.getLOGGER().debug("[Runic Skills] Immersive Jewelry hooks registered");
        });
    }
}
