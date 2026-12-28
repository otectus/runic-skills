package com.otectus.runicskills.mixin.tide;

import com.otectus.runicskills.integration.tide.HandsOnTideBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes Hands-On Fishing cast spawn at RETURN (non-colliding with RunecraftCore's HEAD hook). */
@Pseudo
@Mixin(targets = "com.pockyl.handson_fishing.tackle.TackleEntity", remap = false)
public abstract class MixHandsOnTackleEntity {
    @Inject(
            method = "cast(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lcom/pockyl/handson_fishing/tackle/TackleEntity;",
            at = @At("RETURN"),
            remap = false,
            require = 0,
            expect = 1)
    private static void runicskills$onHandsOnCast(Player player, ItemStack rod, CallbackInfoReturnable<Entity> cir) {
        HandsOnTideBridge.onCast(player, rod, cir.getReturnValue());
    }
}
