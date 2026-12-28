package com.otectus.runicskills.integration;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/**
 * Saints' Dragons presence marker and bootstrap anchor.
 *
 * <p>Dragon-related combat, defense, weapon, heart, and hatchling perks ({@code draconic_fury},
 * {@code dragon_slayer}, {@code mythic_fortitude}, {@code dragon_heart}, {@code dragon_lore},
 * {@code beast_tamer}, {@code dragon_breath_shield}) are harmonized across Ice and Fire and
 * Saint's Dragons in {@link DragonCompat} so installing both dragon mods never double-procs.</p>
 */
public class SaintsDragonsIntegration {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MOD_ID = "saintsdragons";

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public SaintsDragonsIntegration() {
        LOGGER.debug("Saints' Dragons integration loaded; harmonized dragon perks delegated to DragonCompat.");
    }
}
