package com.otectus.runicskills.event;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Fired on the Forge bus after {@code /respec} has reset a player's progression: every skill is back
 * at level 1, every perk rank and passive level is zero, and the Power slots and cooldowns are
 * cleared. Non-cancelable; the reset has already been committed.
 *
 * <p>Posted before the capability is synced to the client, so a subscriber that re-grants something
 * — RunicClasses restores a class's starting levels and starting perks — has its change carried by
 * the same sync instead of producing a second one. A subscriber that changes levels should do so
 * through {@code ProgressionService}, which reconciles attributes and titles itself.
 *
 * <p>Public API since 2.4.0.
 */
public class RespecEvent extends PlayerEvent {

    public RespecEvent(Player player) {
        super(player);
    }
}
