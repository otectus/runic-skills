package com.otectus.runicskills.mixin.parcool;

import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redirects ParCool's {@code openSkillTreeGui(Player)} keybind entrypoint to ParCool's settings
 * screen when ParCool's Skill Tree is disabled in favor of Runic Skills.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.proxy.ClientProxy", remap = false)
public abstract class MixParCoolClientProxy {

    @Shadow(remap = false)
    public abstract void openSettingGui(Player player);

    @Inject(
            method = "openSkillTreeGui(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0,
            expect = 1
    )
    private void runicskills$redirectSkillTreeGuiToSettings(Player player, CallbackInfo ci) {
        if (ParCoolActionBridge.isSkillTreeDisabled()) {
            openSettingGui(player);
            ci.cancel();
        }
    }
}
