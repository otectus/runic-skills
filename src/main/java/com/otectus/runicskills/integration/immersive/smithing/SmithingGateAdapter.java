package com.otectus.runicskills.integration.immersive.smithing;

import com.otectus.immersivesmithing.api.ISmithingRecipeGate;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.runicskills.integration.immersive.ImmersiveGateReasons;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * The CRAFT gate at the Smith's Forge: a recipe whose result the smith could not use is left off the
 * offer list, with the requirement as the reason, and refused again when selected, before any metal
 * or auxiliary is taken. Gating the making rather than the grade is the decision behind this mod's
 * whole Immersive integration: a Masterwork is a reward for skill, never a new requirement.
 */
public final class SmithingGateAdapter implements ISmithingRecipeGate {
    @Override
    public Optional<Component> deny(ServerPlayer smith, SmithingRecipe recipe) {
        if (!SmithingBootstrap.enabled() || recipe == null) return Optional.empty();
        return ImmersiveGateReasons.craftDenial(smith, recipe.result());
    }
}
