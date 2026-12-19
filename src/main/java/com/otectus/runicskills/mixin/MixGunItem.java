package com.otectus.runicskills.mixin;

import com.otectus.runicskills.client.capability.ClientCapabilityAccess;
import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// @Pseudo (since 1.2.1): silently skip the Mixin "@Mixin target was not found"
// WARN when PointBlank isn't installed. Since 1.3.1, RunicSkillsMixinPlugin
// also gates this mixin on ModList containing "pointblank" so Mixin never asks
// Forge's TransformingClassLoader for the target bytecode (which is what
// eliminates the classloader-side "Error loading class" WARN). @Pseudo is
// retained as defence-in-depth.
@Pseudo
@Mixin(GunItem.class)
public class MixGunItem {
    // Point Blank 2.2.0 fires through tryFire(Player, ItemStack, Entity), which resolves the gun's
    // context and delegates to tryFire(Player, OperableGunContext, Entity); the 1.20.1 build took a
    // LocalPlayer. Hooking the stack overload refuses a locked gun before any context is built. Applied
    // only to that build (HookProfiles.POINT_BLANK), so the injector requires its target.
    @Inject(method = "tryFire(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void tryFire(net.minecraft.world.entity.player.Player player, ItemStack itemStack, Entity targetEntity, CallbackInfoReturnable<Boolean> ci){
        // A client mixin still runs on an integrated server's thread; only the local player's
        // attempt is this hook's business, and the server is answered by the server-side gates.
        if (!(player instanceof LocalPlayer)) return;
        if (!player.isCreative()) {
            if (!ClientCapabilityAccess.canUseItemClient(itemStack)) {
                // Vanilla tryFire returns false on failed fire; CallbackInfoReturnable requires
                // an explicit return value when cancellable, otherwise mixin throws.
                ci.setReturnValue(false);
            }
        }
    }

}
