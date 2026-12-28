package com.otectus.runicskills.mixin.tide;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.integration.tide.HandsOnTideBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Observes Hands-On Fishing catch landings and wraps bait consumption cleanly without colliding
 * with RunecraftCore's hooks on {@code CatchRoll;hook}, {@code Landing;treasure}, or
 * {@code Landing;give}.
 */
@Pseudo
@Mixin(targets = "com.pockyl.handson_fishing.tackle.Landing", remap = false)
public abstract class MixHandsOnLanding {
    @Inject(
            method = "land(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lnet/minecraft/world/entity/player/Player;Z)V",
            at = @At("HEAD"),
            remap = false,
            require = 0,
            expect = 1)
    private static void runicskills$beginHandsOnLanding(@Coerce Entity tackle, Player player, boolean silent, CallbackInfo ci) {
        HandsOnTideBridge.beginLanding(tackle, player);
    }

    @WrapOperation(
            method = "land(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lnet/minecraft/world/entity/player/Player;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/pockyl/handson_fishing/compat/Tide;landed(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V",
                    remap = false),
            remap = false,
            require = 0,
            expect = 1)
    private static void runicskills$observeHandsOnFish(ServerPlayer player, ItemStack stack,
                                                       Operation<Void> original) {
        original.call(player, stack);
        HandsOnTideBridge.observeLandedFish(player, stack);
    }

    @WrapOperation(
            method = "land(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lnet/minecraft/world/entity/player/Player;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/pockyl/handson_fishing/tackle/Landing;useBait(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/util/RandomSource;)Z",
                    remap = false),
            remap = false,
            require = 0,
            expect = 1)
    private static boolean runicskills$preserveHandsOnBait(Player player, ItemStack rod, RandomSource random,
                                                           Operation<Boolean> original) {
        if (HandsOnTideBridge.shouldPreserveBait(player, rod)) {
            return false;
        }
        return original.call(player, rod, random);
    }

    @Inject(
            method = "land(Lcom/pockyl/handson_fishing/tackle/TackleEntity;Lnet/minecraft/world/entity/player/Player;Z)V",
            at = @At("RETURN"),
            remap = false,
            require = 0,
            expect = 1)
    private static void runicskills$completeHandsOnLanding(@Coerce Entity tackle, Player player, boolean silent, CallbackInfo ci) {
        HandsOnTideBridge.completeLanding(tackle, player);
    }
}
