package com.otectus.runicskills.registry.powers;

import com.otectus.runicskills.registry.availability.Availability;

/**
 * {@link Availability} in the vocabulary of {@link PowerEligibility}: player-independent, and shared
 * by selection, execution and point accounting.
 */
public final class PowerAvailability {
    private PowerAvailability() {}

    public static PowerEligibility.Reason reason(Power power) {
        if (power == null) return PowerEligibility.Reason.UNKNOWN_POWER;
        var availability = Availability.of(power);
        if (availability.usable()) return PowerEligibility.Reason.ELIGIBLE;
        return switch (availability.reason()) {
            case MISSING_MOD, MISSING_ANY_MOD -> PowerEligibility.Reason.MISSING_DEPENDENCY;
            case NOT_ON_THIS_PLATFORM -> PowerEligibility.Reason.OMITTED_INTEGRATION;
            case DISABLED_BY_CONFIG, DISABLED_BY_DATAPACK, INTEGRATION_DISABLED -> PowerEligibility.Reason.DISABLED_BY_CONFIG;
            case INERT -> PowerEligibility.Reason.INERT_CONTENT;
            default -> PowerEligibility.Reason.MISSING_CAPABILITY;
        };
    }

    public static boolean available(Power power) {
        return power != null && Availability.of(power).usable();
    }
}
