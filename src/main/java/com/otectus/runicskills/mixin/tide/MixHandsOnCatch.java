package com.otectus.runicskills.mixin.tide;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.otectus.runicskills.integration.tide.HandsOnTideBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Applies Tide cast-preparation wait reduction and fish-fight forgiveness onto Hands-On Fishing. */
@Pseudo
@Mixin(targets = "com.pockyl.handson_fishing.tackle.Catch", remap = false)
public abstract class MixHandsOnCatch {
    @ModifyReturnValue(
            method = "fullWait()I",
            at = @At("RETURN"),
            remap = false,
            require = 0,
            expect = 1)
    private int runicskills$adjustHandsOnWait(int original) {
        return HandsOnTideBridge.adjustWait(original, this);
    }

    @ModifyArgs(
            method = "hook(Ljava/util/List;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/pockyl/handson_fishing/tackle/FishFight;escaping(FFZ)Lcom/pockyl/handson_fishing/tackle/FishFight;",
                    remap = false),
            remap = false,
            require = 0,
            expect = 1)
    private void runicskills$forgiveHandsOnFight(Args args) {
        float factor = HandsOnTideBridge.fightEscapeMultiplier(this);
        if (factor < 1.0f) {
            args.set(0, ((Float) args.get(0)) * factor);
            args.set(1, ((Float) args.get(1)) * factor);
        }
    }
}
