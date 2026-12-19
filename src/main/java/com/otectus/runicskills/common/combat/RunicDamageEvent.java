package com.otectus.runicskills.common.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * The health a hit is about to take: after armour, protection, resistance and absorption hearts, before
 * the health change. Mutable and cancellable.
 *
 * <p>This is the stage Forge 1.20.1's {@code LivingDamageEvent} occupied. Runic's handlers on it size
 * committed rewards from the health actually lost (Blood Fury, Siphon Bond, Lingering Binding, Counter
 * Attack) and Last Stand rewrites it so a lethal blow leaves the player standing. NeoForge 1.21.1's
 * {@code LivingDamageEvent.Pre} is mutable but runs <em>before</em> absorption, so its amount overstates
 * the health loss of a player with absorption hearts; {@code LivingDamageEvent.Post} is after the
 * health change and cannot alter it. {@code mixin.MixDamageStages} posts this where Forge called
 * {@code ForgeHooks.onLivingDamage}: the post-absorption read in {@code actuallyHurt}.
 *
 * <p>Cancelling means no health loss, as on Forge.
 */
public class RunicDamageEvent extends LivingEvent implements ICancellableEvent {
    private final DamageSource source;
    private float amount;

    public RunicDamageEvent(LivingEntity entity, DamageSource source, float amount) {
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
