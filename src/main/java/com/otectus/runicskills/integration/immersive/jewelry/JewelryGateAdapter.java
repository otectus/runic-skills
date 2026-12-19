package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.integration.IJewelryCraftGate;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.recipe.JewelryDesignRecipe;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersiveGateReasons;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The CRAFT gate at the Jeweler's Bench: a jeweler may not set a piece they could not wear. The form's
 * own id rules are asked first (an explicit lock on {@code immersive_jewelry:circlet} counts), then the
 * same profile the finished piece will carry, built from the design's form, the blank's metal and the
 * principal stone about to be set.
 */
public final class JewelryGateAdapter implements IJewelryCraftGate {
    @Override
    public Optional<Component> deny(ServerPlayer jeweler, JewelryDesignRecipe design, BlankData blank, List<GemData> stones) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!JewelryBootstrap.enabled() || !cfg.immersiveCraftGates || !cfg.enableItemLocks || design == null) return Optional.empty();
        if (jeweler.isCreative()) return Optional.empty();
        Optional<Component> idRule = ImmersiveGateReasons.craftDenial(jeweler, new ItemStack(JewelryFactory.itemFor(design.form())));
        if (idRule.isPresent()) return idRule;
        if (!cfg.enableImmersiveLockItems) return Optional.empty();
        GemData principal = stones == null || stones.isEmpty() ? null : stones.get(0);
        Map<String, Integer> requirements = ImmersiveJewelryRequirementResolver.requirements(design.form(),
                blank == null ? null : blank.metal(), principal, JewelryDefinitions.server());
        if (ImmersiveJewelryRequirementResolver.meets(jeweler, requirements)) return Optional.empty();
        return Optional.of(ImmersiveGateReasons.locked(design.name(), requirements));
    }
}
