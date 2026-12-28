package com.otectus.runicskills.integration;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Saints' Dragons presence marker on NeoForge 1.21.1 (omitted on this edition; see
 * {@link OmittedIntegrations#SAINTS_DRAGONS}).
 *
 * <p>Harmonized dragon perks ({@code draconic_fury}, {@code dragon_slayer}, {@code mythic_fortitude},
 * {@code dragon_heart}, {@code dragon_lore}, {@code beast_tamer}, {@code dragon_breath_shield})
 * live in {@link DragonCompat} and operate on Ice and Fire on NeoForge 1.21.1.</p>
 */
public class SaintsDragonsIntegration {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Always false on this edition: see {@link OmittedIntegrations#SAINTS_DRAGONS}. */
    public static boolean isModLoaded() {
        return false;
    }

    public SaintsDragonsIntegration() {
        LOGGER.debug("Saints' Dragons integration is omitted on NeoForge 1.21.1.");
    }
}
