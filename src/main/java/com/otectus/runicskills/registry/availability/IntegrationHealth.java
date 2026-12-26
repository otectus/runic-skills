package com.otectus.runicskills.registry.availability;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What happened when each optional integration was started.
 *
 * <p>A mod being installed says nothing about whether the classes written against it could be
 * loaded. {@code RunicSkills.tryLoadIntegration} used to log a failure and move on, which left every
 * perk of that integration on sale with no handler behind it. The outcome is now recorded here and
 * {@link Integration} reads it, so a failed start makes the dependent features unavailable.
 */
public final class IntegrationHealth {

    /** Mod id to the first failure recorded for it. */
    private static final Map<String, String> FAILURES = new ConcurrentHashMap<>();

    private IntegrationHealth() {
    }

    public static void failed(String modId, String detail) {
        FAILURES.putIfAbsent(modId, detail == null ? "" : detail);
    }

    public static boolean hasFailed(String modId) {
        return !FAILURES.isEmpty() && FAILURES.containsKey(modId);
    }

    public static Map<String, String> failures() {
        return Map.copyOf(FAILURES);
    }

    /** Test seam: forgets a failure recorded by a test. */
    public static void clearForTests(String modId) {
        FAILURES.remove(modId);
    }
}
