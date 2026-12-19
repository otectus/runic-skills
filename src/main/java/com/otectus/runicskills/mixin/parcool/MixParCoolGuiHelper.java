package com.otectus.runicskills.mixin.parcool;

import com.alrex.parcool.client.gui.GuiHelper;
import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redirects ParCool's {@code GuiHelper.openSkillTreeGui(Player)} keybind entrypoint to ParCool's
 * settings screen when ParCool's Skill Tree is disabled in favor of Runic Skills.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.client.gui.GuiHelper", remap = false)
public abstract class MixParCoolGuiHelper {

    @Inject(
            method = "openSkillTreeGui(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 1
    )
    private static void runicskills$redirectSkillTreeGuiToSettings(Player player, CallbackInfo ci) {
        if (ParCoolActionBridge.isSkillTreeDisabled()) {
            GuiHelper.openSettingGui(player);
            ci.cancel();
        }
    }
}
