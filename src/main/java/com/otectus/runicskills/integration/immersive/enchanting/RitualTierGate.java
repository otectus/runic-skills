package com.otectus.runicskills.integration.immersive.enchanting;

import com.otectus.immersiveenchanting.api.OfferSnapshot;
import com.otectus.immersiveenchanting.api.event.RitualPlanEvent;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.perk.ScaledRequirement;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Magic requirements on Immersive Enchanting offers, by power band.
 *
 * <p>The plan event fires before complexity is computed, so the tier is not yet known; what is known
 * is the offer's displayed cost against the table's full power ({@code referenceMaxCost}: 30 for a
 * vanilla table, 50 for Apotheosis's). That ratio in six steps is the band, and each band has a
 * reviewed Magic level in the configuration. The same event is posted for previews, so a locked offer
 * is drawn locked with this reason before the player commits anything.
 *
 * <p>Only this class names {@code RitualPlanEvent#deny}, a 1.1.0 method; the bridge reaches it only
 * after {@code ImmersiveSeams} confirmed the installed build has it.
 */
public final class RitualTierGate {
    private RitualTierGate() {
    }

    static void apply(RitualPlanEvent event, ServerPlayer player, HandlerCommonConfig cfg) {
        if (player.isCreative() || !cfg.enableItemLocks) return;
        int band = band(event.getSnapshot());
        int reviewed = reviewedLevel(cfg, band);
        if (reviewed <= 0) return;
        int required = ScaledRequirement.forConfiguredCap(reviewed);
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null || capability.getSkillLevel("magic") >= required) return;
        Skill magic = RegistrySkills.getSkill("magic");
        Component name = magic != null ? Component.translatable(magic.getKey()) : Component.literal("Magic");
        event.deny(Component.translatable("message.runicskills.immersive.ritual_locked", name, required));
    }

    static boolean denied(RitualPlanEvent event) {
        return event.isDenied();
    }

    /** 0..5: the offer's displayed cost as a share of the table's full power, in six steps. */
    static int band(OfferSnapshot snapshot) {
        return band(snapshot.displayedRequirement(), snapshot.difficultyScale().referenceMaxCost());
    }

    /** The band arithmetic on its own, for tests: {@code displayed} against {@code referenceMaxCost} in six steps. */
    public static int band(int displayedRequirement, double referenceMaxCost) {
        double reference = Math.max(1.0, referenceMaxCost);
        int band = (int) Math.floor(6.0 * displayedRequirement / reference);
        return Math.max(0, Math.min(5, band));
    }

    /** The reviewed level for a band, for tests and the diagnostics. */
    public static int reviewedLevelFor(int band) {
        return reviewedLevel(HandlerCommonConfig.HANDLER.instance(), band);
    }

    static int reviewedLevel(HandlerCommonConfig cfg, int band) {
        return switch (band) {
            case 0 -> cfg.immersiveRitualBand0MagicLevel;
            case 1 -> cfg.immersiveRitualBand1MagicLevel;
            case 2 -> cfg.immersiveRitualBand2MagicLevel;
            case 3 -> cfg.immersiveRitualBand3MagicLevel;
            case 4 -> cfg.immersiveRitualBand4MagicLevel;
            default -> cfg.immersiveRitualBand5MagicLevel;
        };
    }
}
