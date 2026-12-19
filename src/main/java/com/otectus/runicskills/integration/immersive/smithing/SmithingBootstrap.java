package com.otectus.runicskills.integration.immersive.smithing;

import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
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
 * Everything this mod does about Immersive Smithing, wired up once when that mod is installed.
 *
 * <p>Reached only by fully-qualified name from {@code RunicSkills.tryLoadIntegration}, so no class in
 * this package enters the main constant pool. Registration happens on presence; every bridge reads
 * {@code enableImmersiveSmithingIntegration} live at its entry point (RS10-011). The sister-API hooks
 * are registered in common setup, each behind the {@link ImmersiveSeams} probe for the class it needs,
 * so an Immersive Smithing 1.0.0 costs exactly the features built on 1.1.0's seams.
 */
public final class SmithingBootstrap {
    static final String MOD_ID = ImmersivePresence.SMITHING;

    private static final List<ImmersiveSeams.Seam> SEAMS = List.of(
            ImmersiveSeams.Seam.SMITHING_ITEM_SMITHED_EVENT, ImmersiveSeams.Seam.SMITHING_RECIPE_GATE,
            ImmersiveSeams.Seam.SMITHING_COST_MODIFIER, ImmersiveSeams.Seam.SMITHING_ASSIST);

    public SmithingBootstrap() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveCompatibilityStatus.publish(MOD_ID, cfg.enableImmersiveSmithingIntegration
                ? ImmersiveCompatibilityStatus.State.ACTIVE : ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG, SEAMS, "");
        MinecraftForge.EVENT_BUS.register(new SmithingCraftBridge());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().enableImmersiveSmithingIntegration;
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.SMITHING_RECIPE_GATE)) {
                ImmersiveSmithingAPI.registerRecipeGate(new SmithingGateAdapter());
            }
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.SMITHING_COST_MODIFIER)) {
                ImmersiveSmithingAPI.registerCostModifier(new SmithingCostAdapter());
            }
            if (ImmersiveSeams.available(ImmersiveSeams.Seam.SMITHING_ASSIST)) {
                ImmersiveSmithingAPI.registerAssistSource(new SmithingAssistAdapter());
            }
            RunicSkills.getLOGGER().debug("[Runic Skills] Immersive Smithing hooks registered");
        });
    }
}
