package com.otectus.runicskills.mixin.tide;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.otectus.runicskills.integration.tide.HandsOnTideBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.List;

/** Opens a Favor-from-the-Deep species-weighting scope around Hands-On Fishing's Tide pool roll. */
@Pseudo
@Mixin(targets = "com.pockyl.handson_fishing.tackle.CatchRoll", remap = false)
public abstract class MixHandsOnCatchRoll {
    @WrapMethod(
            method = "roll(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lcom/pockyl/handson_fishing/tackle/CatchRoll$Pools;)Ljava/util/List;",
            remap = false,
            require = 0,
            expect = 1)
    private static List<ItemStack> runicskills$handsOnSpeciesWeightScope(@Coerce Entity tackle, @Coerce Object pools,
                                                                         Operation<List<ItemStack>> original) {
        try (var ignored = HandsOnTideBridge.rollScope(tackle)) {
            return original.call(tackle, pools);
        }
    }
}
