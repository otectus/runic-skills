package com.otectus.runicskills.mixin.parcool;

import com.alrex.parcool.api.action.ActionEntry;
import com.alrex.parcool.common.Parkourability;
import com.otectus.runicskills.integration.parcool.ParCoolActionBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Transfers ParCool's {@code learned(ActionEntry)} authority to Runic Skills' perks when
 * ParCool 4.x integration and action gating are enabled.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.Parkourability", remap = false)
public abstract class MixParCoolParkourability {

    @Inject(
            method = "learned(Lcom/alrex/parcool/api/action/ActionEntry;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0,
            expect = 1
    )
    private void runicskills$delegateLearnedToPerks(ActionEntry<?> actionEntry, CallbackInfoReturnable<Boolean> cir) {
        Boolean decision = ParCoolActionBridge.overrideLearned((Parkourability) (Object) this, actionEntry);
        if (decision != null) {
            cir.setReturnValue(decision);
        }
    }
}
