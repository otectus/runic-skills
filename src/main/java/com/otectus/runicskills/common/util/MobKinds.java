package com.otectus.runicskills.common.util;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;

/**
 * Vanilla's creature classification, which 1.20.5 moved from {@code MobType} to entity-type tags.
 *
 * <p>The four non-default {@code MobType}s of 1.20.1 became {@code #minecraft:undead},
 * {@code #minecraft:arthropod}, {@code #minecraft:illager} and {@code #minecraft:aquatic}; a creature
 * in none of them is what {@code MobType.UNDEFINED} used to mean. Tags are datapack-extensible, so a
 * modded creature a pack files under one of them now counts too.
 */
public final class MobKinds {
    private MobKinds() {}

    /** Whether vanilla files this creature under any kind, i.e. it was not {@code MobType.UNDEFINED}. */
    public static boolean isClassified(LivingEntity entity) {
        var type = entity.getType();
        return type.is(EntityTypeTags.UNDEAD) || type.is(EntityTypeTags.ARTHROPOD)
                || type.is(EntityTypeTags.ILLAGER) || type.is(EntityTypeTags.AQUATIC);
    }

    public static boolean isUndead(LivingEntity entity) {
        return entity.getType().is(EntityTypeTags.UNDEAD);
    }

    public static boolean isArthropod(LivingEntity entity) {
        return entity.getType().is(EntityTypeTags.ARTHROPOD);
    }
}
