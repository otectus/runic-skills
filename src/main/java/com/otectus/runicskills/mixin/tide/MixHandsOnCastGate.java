package com.otectus.runicskills.mixin.tide;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.otectus.runicskills.integration.tide.HandsOnTideBridge;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Server-authoritative cast gate on Hands-On Fishing's rod cast check so players below the fishing
 * skill threshold can open {@code RodStation} via Sneak+Right-Click to rig tackle without being
 * able to cast the rod (via Right-Click or hand-swing cast).
 */
@Pseudo
@Mixin(targets = "com.pockyl.handson_fishing.compat.ProjectMmo", remap = false)
public abstract class MixHandsOnCastGate {
    @ModifyReturnValue(
            method = "allows(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"),
            remap = false,
            require = 0,
            expect = 1)
    private static boolean runicskills$gateHandsOnCast(boolean original, Player player, ItemStack rod) {
        return original && HandsOnTideBridge.allowsCast(player, rod);
    }
}
