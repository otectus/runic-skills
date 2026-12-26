package com.otectus.runicskills.mixin.parcool;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import com.otectus.runicskills.integration.parcool.ParCoolV3ActionInfoOwner;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;

/**
 * Gates ParCool 3.4.3.3-NF {@code ActionInfo.can(Class)} checks on Runic Skills' {@code parcool_*}
 * perks while preserving every native ParCool client/server permission check.
 */
@Pseudo
@Mixin(targets = "com.alrex.parcool.common.info.ActionInfo", remap = false)
public class MixParCoolV3ActionInfo implements ParCoolV3ActionInfoOwner {

    @Unique
    @Nullable
    private WeakReference<Player> runicskills$owner;

    @Override
    public void runicskills$bindOwner(@Nullable Player player) {
        if (player == null) return;
        Player current = this.runicskills$owner != null ? this.runicskills$owner.get() : null;
        if (current != player) {
            this.runicskills$owner = new WeakReference<>(player);
        }
    }

    @Override
    @Nullable
    public Player runicskills$getOwner() {
        return this.runicskills$owner != null ? this.runicskills$owner.get() : null;
    }

    @ModifyReturnValue(
            method = "can(Ljava/lang/Class;)Z",
            at = @At("RETURN"),
            remap = false,
            require = 1
    )
    private boolean runicskills$gateAction(boolean original, Class<?> actionClass) {
        if (!original) {
            return false;
        }
        return ParCoolV3ActionBridge.canUseAction(runicskills$getOwner(), actionClass);
    }
}
