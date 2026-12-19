package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.powers.PowerRuntime;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.powers.PowerDispatch;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses the default "any damage breaks invisibility" rule for projectile spells when
 * the attacker has Trickster's Aria equipped and the .suppress ProcWindow is open. Melee
 * and touch damage still break invis (preserves counterplay).
 *
 * @Pseudo + remap=false: ISS is an optional dependency. The mixin self-disables when the
 * target class isn't on the classpath. Target re-verified against ISS 8680180 (1.20.1-3.16.3):
 * io.redspace.ironsspellbooks.effect.TrueInvisibilityEffect.onDealDamage(RunicHurtEvent).
 */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.effect.TrueInvisibilityEffect", remap = false)
public abstract class MixTrueInvisibilityEffect {

    // Iron's 1.21.1-3.16.3 breaks True Invisibility from a LivingIncomingDamageEvent listener
    // (NeoForge's pre-shield damage event; Forge 1.20.1 used LivingHurtEvent). Applied only to that
    // build (HookProfiles.IRONS_SPELLBOOKS), so the injector requires its target: a reshaped method is
    // a verification failure (checkMixinTargets), not a Power that silently stops working.
    @Inject(method = "onDealDamage(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void runicskills$tricksterAriaSuppress(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event, CallbackInfo ci) {
        if (event == null) return;
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof Player player)) return;
        if (!PowerDispatch.isEquipped(player, RegistryPowers.TRICKSTERS_ARIA)) return;
        Power p = RegistryPowers.TRICKSTERS_ARIA.get();
        if (!PowerRuntime.ProcWindows.active(player.getUUID(),
                p.getName() + ".suppress",
                player.level().getGameTime())) return;
        if (!(event.getSource().getDirectEntity() instanceof Projectile)) return;
        ci.cancel();
    }
}
