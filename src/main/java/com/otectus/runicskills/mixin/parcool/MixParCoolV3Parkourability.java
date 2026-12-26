package com.otectus.runicskills.mixin.parcool;

import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Binds each ParCool 3.4.3.3 {@code Parkourability}'s {@code ActionInfo} to its owning
 * {@link Player} so {@code ActionInfo.can(Class)} can evaluate per-player Runic perks on both
 * client and server without altering ParCool's disk-saved limitation files.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.capability.Parkourability", remap = false)
public class MixParCoolV3Parkourability {

    @Inject(
            method = "get(Lnet/minecraft/world/entity/player/Player;)Lcom/alrex/parcool/common/capability/Parkourability;",
            at = @At("RETURN"),
            remap = false
    )
    private static void runicskills$bindActionInfoOwner(Player player, CallbackInfoReturnable<Object> cir) {
        ParCoolV3ActionBridge.bindParkourabilityOwner(player, cir.getReturnValue());
    }
}
