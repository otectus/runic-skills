package com.otectus.runicskills.integration.immersive.smithing;

import com.otectus.immersivesmithing.api.ISmithingCostModifier;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Frugal Smith (metal units) and Patient Grinder (refinement levels), on Immersive Smithing's cost seam. */
public final class SmithingCostAdapter implements ISmithingCostModifier {
    @Override
    public int metalUnits(ServerPlayer smith, SmithingRecipe recipe, int units) {
        if (!SmithingBootstrap.enabled() || !ImmersivePerks.enabled(RegistryPerks.IMS_FRUGAL_SMITH, smith)) return units;
        int percent = HandlerCommonConfig.HANDLER.instance().imsFrugalSmithPercent;
        // The forge floors at one unit itself; rounding down keeps a small recipe from becoming free.
        return Math.max(1, units - (int) Math.floor(units * percent / 100.0));
    }

    @Override
    public int refinementLevelCost(ServerPlayer smith, ItemStack piece, int levels) {
        if (!SmithingBootstrap.enabled() || !ImmersivePerks.enabled(RegistryPerks.IMS_PATIENT_GRINDER, smith)) return levels;
        return Math.max(0, levels - HandlerCommonConfig.HANDLER.instance().imsPatientGrinderLevels);
    }
}
