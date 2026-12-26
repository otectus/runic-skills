package com.otectus.runicskills.registry.availability;

import java.util.Locale;

/** The kinds of content whose availability is decided centrally. */
public enum FeatureKind {
    PERK, PASSIVE, POWER, TITLE;

    /** Lower-case name used in datapacks, commands and lang keys. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
