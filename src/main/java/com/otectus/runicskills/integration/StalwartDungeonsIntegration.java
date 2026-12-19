package com.otectus.runicskills.integration;

import net.neoforged.fml.ModList;

public class StalwartDungeonsIntegration {

    private static final String MOD_ID = "stalwart_dungeons";

    /** Always false on this edition: see {@link OmittedIntegrations#STALWART_DUNGEONS}. */
    public static boolean isModLoaded() {
        return false;
    }
}
