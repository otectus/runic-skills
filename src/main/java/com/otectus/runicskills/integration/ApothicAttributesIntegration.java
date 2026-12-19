package com.otectus.runicskills.integration;

import net.neoforged.fml.ModList;

/**
 * Handles detection of Apothic Attributes.
 * When loaded, Runic Skills delegates overlapping attributes to Apothic's native system.
 *
 * <p>The mod id is {@code apothic_attributes} on NeoForge 1.21.1 (classes under
 * {@code dev.shadowsoffire.apothic_attributes}); the Forge 1.20.1 line called it {@code attributeslib}.
 */
public class ApothicAttributesIntegration {

    public static boolean isModLoaded() {
        return ModList.get().isLoaded("apothic_attributes");
    }
}
