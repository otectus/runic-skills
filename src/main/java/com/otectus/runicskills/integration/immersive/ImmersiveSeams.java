package com.otectus.runicskills.integration.immersive;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The classes each Immersive integration reaches for, probed by name.
 *
 * <p>Runic Skills is built against Immersive 1.1.0, whose progression hooks (Tanning's two events, the
 * recipe and craft gates, the assist sources, Enchanting's plan denial) do not exist in 1.0.0. A bootstrap
 * asks here before it registers a bridge that needs one, so an older sibling costs exactly the features
 * built on the missing seam and nothing else, and {@link ImmersiveCompatibilityStatus} can say which.
 *
 * <p>Names are strings on purpose: this class is common code and must load on an installation that has
 * none of the mods, so it may not carry a class literal for any of them.
 */
public final class ImmersiveSeams {
    /** A seam: what it is for and the class that has to exist for it. */
    public enum Seam {
        SMITHING_ITEM_SMITHED_EVENT("com.otectus.immersivesmithing.api.event.ItemSmithedEvent", "quench rewards and quality perks"),
        SMITHING_RECIPE_GATE("com.otectus.immersivesmithing.api.ISmithingRecipeGate", "CRAFT gating at the forge"),
        SMITHING_COST_MODIFIER("com.otectus.immersivesmithing.api.ISmithingCostModifier", "Frugal Smith and Patient Grinder"),
        SMITHING_ASSIST("com.otectus.immersivesmithing.api.ISmithingAssistSource", "Steady Hammer"),
        TANNING_FLESHED_EVENT("com.otectus.immersivetanning.api.event.HideFleshedEvent", "Clean Flesh"),
        TANNING_STITCHED_EVENT("com.otectus.immersivetanning.api.event.LeatherworkStitchedEvent", "stitch rewards and quality perks"),
        TANNING_RECIPE_GATE("com.otectus.immersivetanning.api.ILeatherworkRecipeGate", "CRAFT gating at the bench"),
        TANNING_ASSIST("com.otectus.immersivetanning.api.ITanningAssistSource", "Sure Hand"),
        JEWELRY_CRAFTED_EVENT("com.otectus.immersivejewelry.api.event.JewelryCraftedEvent", "setting rewards and quality perks"),
        JEWELRY_CUT_EVENT_SETTABLE("com.otectus.immersivejewelry.api.event.GemCutEvent", "Lapidary's Eye and Gem Saver", "setCutQuality"),
        JEWELRY_CRAFT_GATE("com.otectus.immersivejewelry.api.integration.IJewelryCraftGate", "CRAFT gating at the jeweler's bench"),
        JEWELRY_WEAR_GATE("com.otectus.immersivejewelry.api.integration.IJewelryWearGate", "worn-piece gating"),
        JEWELRY_ASSIST("com.otectus.immersivejewelry.api.integration.IJewelryAssistSource", "Careful Facets"),
        ENCHANTING_PLAN_EVENT("com.otectus.immersiveenchanting.api.event.RitualPlanEvent", "Attuned Hands"),
        ENCHANTING_PLAN_DENIAL("com.otectus.immersiveenchanting.api.event.RitualPlanEvent", "ritual tier gates", "deny"),
        ENCHANTING_RESULT_EVENT("com.otectus.immersiveenchanting.api.event.RitualResultEvent", "ritual rewards, refunds and re-homed Enchanting Lore perks"),
        APOTHEOSIS_ASSIST("com.otectus.immersiveapotheosis.api.IPerformanceAssistSource", "Practiced Hands");

        public final String className;
        public final String purpose;
        /** A method that must exist on the class too, or {@code null} when the class alone is the seam. */
        public final String requiredMethod;

        Seam(String className, String purpose) {
            this(className, purpose, null);
        }

        Seam(String className, String purpose, String requiredMethod) {
            this.className = className;
            this.purpose = purpose;
            this.requiredMethod = requiredMethod;
        }
    }

    private static final Map<Seam, Boolean> PROBED = Collections.synchronizedMap(new LinkedHashMap<>());

    private ImmersiveSeams() {
    }

    /**
     * Whether the seam's class (and method, when one is named) is on the classpath. Initialisation is
     * not triggered: the probe only asks whether the class can be found, which is the question a later
     * {@code NoClassDefFoundError} would otherwise answer the hard way.
     */
    public static boolean available(Seam seam) {
        return PROBED.computeIfAbsent(seam, ImmersiveSeams::probe);
    }

    private static boolean probe(Seam seam) {
        try {
            Class<?> type = Class.forName(seam.className, false, ImmersiveSeams.class.getClassLoader());
            if (seam.requiredMethod == null) return true;
            for (var method : type.getMethods()) {
                if (method.getName().equals(seam.requiredMethod)) return true;
            }
            return false;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Test seam: forgets every probe result. */
    public static void reset() {
        PROBED.clear();
    }
}
