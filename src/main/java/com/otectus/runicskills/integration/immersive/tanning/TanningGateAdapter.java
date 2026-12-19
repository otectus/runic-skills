package com.otectus.runicskills.integration.immersive.tanning;

import com.otectus.immersivetanning.api.ILeatherworkRecipeGate;
import com.otectus.immersivetanning.recipe.LeatherworkingRecipe;
import com.otectus.runicskills.integration.immersive.ImmersiveGateReasons;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** The CRAFT gate at the Leatherworker's Bench; see {@code SmithingGateAdapter} for the rule. */
public final class TanningGateAdapter implements ILeatherworkRecipeGate {
    @Override
    public Optional<Component> deny(ServerPlayer player, LeatherworkingRecipe recipe) {
        if (!TanningBootstrap.enabled() || recipe == null) return Optional.empty();
        return ImmersiveGateReasons.craftDenial(player, recipe.result());
    }
}
