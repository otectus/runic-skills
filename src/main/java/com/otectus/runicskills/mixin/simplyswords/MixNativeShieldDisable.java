package com.otectus.runicskills.mixin.simplyswords;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.otectus.runicskills.integration.simplyswords.MoreShield;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(Player.class)
public abstract class MixNativeShieldDisable {
    @WrapMethod(method="blockUsingShield(Lnet/minecraft/world/entity/LivingEntity;)V", require=1)
    private void runicskills$shieldAttacker(LivingEntity attacker,Operation<Void> original) {
        try(var scope=MoreShield.block(attacker)) {original.call(attacker);}
    }
    // 1.21.1: disableShield() takes no argument (1.20.1's took a guaranteed-disable flag) and cools
    // down whatever item is in use, so the shield is read from the use item rather than Items.SHIELD.
    @WrapMethod(method="disableShield()V", require=1)
    private void runicskills$shieldCommit(Operation<Void> original) {
        Player victim=(Player)(Object)this;var actor=MoreShield.actor();
        var shield=victim.getUseItem().getItem();
        boolean blocking=victim.isBlocking() && !victim.getCooldowns().isOnCooldown(shield);
        original.call();
        if(blocking && !victim.isBlocking() && victim.getCooldowns().isOnCooldown(shield))MoreShield.disabled(actor,victim);
    }
}
