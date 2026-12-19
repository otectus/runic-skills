package com.otectus.runicskills.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * {@code AbstractArrow#setPierceLevel} became private in 1.21, when piercing moved to the firing
 * weapon's enchantment effects. The Power that grants "pierce one extra entity" still sets the
 * arrow's own pierce level, which is the field every piercing check reads, exactly as on 1.20.1.
 */
@Mixin(AbstractArrow.class)
public interface MixAbstractArrowAccess {
    @Invoker("setPierceLevel")
    void runicskills$setPierceLevel(byte pierceLevel);
}
