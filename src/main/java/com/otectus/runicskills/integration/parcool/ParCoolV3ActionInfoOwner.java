package com.otectus.runicskills.integration.parcool;

import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/**
 * Owner-binding contract implemented on ParCool 3.4.3.3-NF's {@code ActionInfo} by
 * {@code MixParCoolV3ActionInfo}. Contains only vanilla Minecraft types so it never links a
 * version-specific {@code com.alrex} class.
 */
public interface ParCoolV3ActionInfoOwner {

    void runicskills$bindOwner(@Nullable Player player);

    @Nullable
    Player runicskills$getOwner();
}
