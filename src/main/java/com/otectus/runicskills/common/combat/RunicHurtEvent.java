package com.otectus.runicskills.common.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * A hit about to be mitigated: after the shield and post-hit invulnerability have taken their share,
 * before armour, enchantment protection, resistance and absorption. Mutable and cancellable.
 *
 * <p>This is the stage Forge 1.20.1's {@code LivingHurtEvent} occupied, and every Runic handler that
 * used that event was written against it: pre-armour arithmetic (a multiplier is applied before armour
 * reduces it), and procs that fire only for a hit that got past a raised shield and past the victim's
 * hurt cooldown. NeoForge 1.21.1 has no event there: {@code LivingIncomingDamageEvent} fires before the
 * shield and invulnerability checks, so a proc on it would fire for a blocked or cooled-down hit, and
 * {@code LivingDamageEvent.Pre} fires after armour, so a pre-armour multiplier moved there would change
 * value. {@code mixin.MixDamageStages} posts this from the head of {@code actuallyHurt} in
 * {@code LivingEntity} and in {@code Player} (which reimplements it), which is exactly where Forge called
 * {@code ForgeHooks.onLivingHurt}.
 *
 * <p>Cancelling, or leaving the amount at or below zero, ends the hit there, as on Forge: no armour
 * wear, no health loss, no {@link RunicDamageEvent}, no {@code LivingDamageEvent.Pre/Post}.
 */
public class RunicHurtEvent extends LivingEvent implements ICancellableEvent {
    private final DamageSource source;
    private float amount;

    public RunicHurtEvent(LivingEntity entity, DamageSource source, float amount) {
        super(entity);
        this.source = source;
        this.amount = amount;
    }

    public DamageSource getSource() {
        return source;
    }

    public float getAmount() {
        return amount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }
}
