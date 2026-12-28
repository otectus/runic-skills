package com.otectus.runicskills.registry.availability;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What one built-in feature depends on, and what it does when it cannot have it.
 *
 * @param allOf      integrations that must all be usable
 * @param anyOf      alternatives, of which one is enough; empty when there are none
 * @param probe      a finer question than "is the integration usable", or {@link Probe#NONE}
 * @param capability the argument of the probe: the capability names a Tinkers' probe needs, or an item id prefix
 * @param fallback   whether the feature runs a standalone behaviour of its own instead of being
 *                   disabled. The behaviour is described by {@code <description key>.fallback}
 * @param note       why the feature is kept, adapted or disabled; printed in the compatibility matrix
 */
public record FeatureRule(FeatureKind kind, String id, List<Integration> allOf, List<Integration> anyOf,
                          Probe probe, String capability, boolean fallback, String note) {

    /** Questions only running code can answer. {@link FeatureProbes} holds the answers. */
    public enum Probe {
        NONE,
        /** A Tinkers' seam: {@code enableTConstructPerks} or {@code Powers} plus the named capabilities. */
        TCONSTRUCT,
        /** {@code enableImmersivePerks} or {@code enableImmersivePowers}. */
        IMMERSIVE,
        /** The verified-artifact evidence kept by {@code IntegrationRuntime}. */
        EVIDENCE,
        /** ParCool's per-version action support. */
        PARCOOL_ACTION,
        /** ParCool's stamina, unless another mod owns stamina. */
        PARCOOL_STAMINA,
        /** Whether any registered item is runic, by the rule the effects themselves use. */
        RUNIC_ITEMS,
        /** Whether any registered item id starts with the named prefix; mods drop content between editions. */
        ITEM_PREFIX,
        /** Whether the backpack stack size is Runic Skills' to change. */
        STACK_OWNERSHIP,
        /** Scholar only reveals what {@code enableScholarEnchantmentHiding} hides. */
        ENCHANTMENT_HIDING
    }

    public FeatureRule {
        allOf = List.copyOf(allOf);
        anyOf = List.copyOf(anyOf);
    }

    /** Whether the feature needs nothing beyond Runic Skills and vanilla. */
    public boolean standalone() {
        return allOf.isEmpty() && anyOf.isEmpty() && probe == Probe.NONE;
    }

    /** The first integration problem, ignoring {@link #probe}, or {@code null}. */
    @Nullable
    FeatureAvailability integrationProblem() {
        for (Integration integration : allOf) {
            FeatureAvailability problem = integration.problem();
            if (problem != null) return problem;
        }
        if (anyOf.isEmpty()) return null;
        FeatureAvailability present = null;
        FeatureAvailability platformOmitted = null;
        java.util.List<Integration> supportedAlternatives = new java.util.ArrayList<>();
        for (Integration integration : anyOf) {
            FeatureAvailability problem = integration.problem();
            if (problem == null) return null;
            if (problem.reason() == FeatureAvailability.Reason.NOT_ON_THIS_PLATFORM) {
                if (platformOmitted == null) platformOmitted = problem;
                continue;
            }
            supportedAlternatives.add(integration);
            // An installed alternative that is broken or switched off is the more useful thing to
            // report: "none of these is installed" would be untrue.
            if (present == null && problem.reason() != FeatureAvailability.Reason.MISSING_MOD) present = problem;
        }
        if (present != null) return present;
        if (supportedAlternatives.isEmpty()) return platformOmitted;
        if (supportedAlternatives.size() == 1) {
            return FeatureAvailability.unavailable(FeatureAvailability.Reason.MISSING_MOD,
                    supportedAlternatives.get(0).displayName());
        }
        return FeatureAvailability.unavailable(FeatureAvailability.Reason.MISSING_ANY_MOD,
                supportedAlternatives.stream().map(Integration::displayName).toArray(String[]::new));
    }
}
