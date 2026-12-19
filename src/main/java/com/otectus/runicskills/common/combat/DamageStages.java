package com.otectus.runicskills.common.combat;

import com.otectus.runicskills.integration.common.RunicGuard;
import com.otectus.runicskills.integration.common.WeaponCombat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

import java.util.Stack;

/**
 * Posts {@link RunicHurtEvent} and {@link RunicDamageEvent} from inside {@code actuallyHurt}; called by
 * {@code mixin.MixDamageStages} (for {@code LivingEntity}) and {@code mixin.MixPlayerDamageStages} (for
 * {@code Player}, which reimplements the method).
 *
 * <p>NeoForge keeps the amount of the hit being processed in a {@link DamageContainer} on a per-entity
 * stack, and reads it back rather than a local after every stage, so both events write their result
 * into the container: that is what keeps armour, absorption, {@code LivingDamageEvent.Post} and the
 * rest of {@code hurt()} consistent with what a Runic handler decided.
 *
 * <p>The health stage also runs what Forge's {@code MixGuardDamage} wrapped around
 * {@code ForgeHooks.onLivingDamage}: after every listener, the four-mod primary-hit accounting
 * ({@link WeaponCombat#primaryDamage}) and then Runic Guard ({@link RunicGuard#afterCallbacks}), in that
 * order, against the Guard snapshot taken before any callback could grant one.
 *
 * <p>A handler's amount is sanitised on the way back: a non-finite amount, or a negative one at the
 * health stage, becomes zero. Forge applied whatever it was given, so a NaN poisoned the victim's
 * health and a negative health loss healed; no Runic handler sets either on purpose.
 */
public final class DamageStages {
    private DamageStages() {}

    /**
     * The pre-armour stage. Returns {@code true} when the hit ends here (cancelled, or nothing left),
     * in which case the caller cancels {@code actuallyHurt}.
     */
    public static boolean hurt(LivingEntity entity, DamageSource source, Stack<DamageContainer> containers) {
        if (entity.level().isClientSide() || containers.isEmpty()) return false;
        // actuallyHurt does nothing for a source the entity is invulnerable to; Forge posted
        // LivingHurtEvent inside that same branch, so neither does this.
        if (entity.isInvulnerableTo(source)) return false;
        DamageContainer container = containers.peek();
        RunicHurtEvent event = new RunicHurtEvent(entity, source, container.getNewDamage());
        NeoForge.EVENT_BUS.post(event);
        float amount = event.isCanceled() ? 0.0F : event.getAmount();
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            container.setNewDamage(0.0F);
            return true;
        }
        container.setNewDamage(amount);
        return false;
    }

    /** The post-absorption stage: returns the health this hit takes. */
    public static float damage(LivingEntity entity, DamageSource source, Stack<DamageContainer> containers,
                               float healthLoss, RunicGuard.Incoming guard) {
        if (entity.level().isClientSide() || containers.isEmpty()) return healthLoss;
        RunicDamageEvent event = new RunicDamageEvent(entity, source, healthLoss);
        NeoForge.EVENT_BUS.post(event);
        float amount = event.isCanceled() ? 0.0F : event.getAmount();
        if (!Float.isFinite(amount) || amount < 0.0F) amount = 0.0F;
        amount = WeaponCombat.primaryDamage(entity, source, amount);
        if (guard != null) amount = RunicGuard.afterCallbacks(entity, source, amount, guard);
        if (!Float.isFinite(amount) || amount < 0.0F) amount = 0.0F;
        if (amount != healthLoss) containers.peek().setNewDamage(amount);
        return amount;
    }

    /** Records the committed health loss of a hit, including a hit that ended at the hurt stage. */
    public static void landed(LivingEntity entity, DamageSource source, float healthLost) {
        if (entity.level().isClientSide()) return;
        WeaponCombat.landed(entity, source, healthLost);
    }
}
