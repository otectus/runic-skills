package com.otectus.runicskills.mixin.parcool;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hides the "Skilltree" button inside {@code ParCoolSettingScreen} when ParCool's Skill Tree is
 * disabled in favor of Runic Skills.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.client.gui.screen.ParCoolSettingScreen", remap = false)
public abstract class MixParCoolSettingScreen {

    @WrapOperation(
            method = "initWidgets()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;get()Ljava/lang/Object;",
                    remap = false
            ),
            remap = false,
            require = 1
    )
    private Object runicskills$hideSkillTreeButton(ModConfigSpec.BooleanValue instance, Operation<Object> original) {
        if (ParCoolActionBridge.isSkillTreeDisabled()) {
            return Boolean.FALSE;
        }
        return original.call(instance);
    }
}
