package com.otectus.runicskills.integration.immersive;

import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerTier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * The four Artisan Powers, described once: tier, cooldown, the window each opens and the mod each
 * needs. Common code, so it names no Immersive class: {@code RegistryPowers} registers the four on
 * every install so a save that holds one keeps resolving it, {@code PowerAvailability} explains why
 * one cannot be equipped, and only the per-mod dispatchers (reached through the bootstraps) touch a
 * sister API.
 *
 * <p>All four share one shape: a fine piece of work opens a window during which the next piece of
 * work gets help. The trigger and the help both live on seams this integration already uses, so a
 * Power is never inert while its mod is present and enabled.
 */
public final class ImmersivePowers {
    public static final String QUENCHING_BREATH = "ims_quenching_breath";
    public static final String TANNERS_RHYTHM = "imt_tanners_rhythm";
    public static final String LAPIDARY_TRANCE = "imj_lapidary_trance";
    public static final String RUNEBINDERS_FOCUS = "ime_runebinders_focus";

    /** One Power's fixed facts. Windows and cooldowns are in ticks. */
    public record Definition(String modId, PowerTier tier, int windowTicks, int icdTicks) {
    }

    public static final Map<String, Definition> DEFINITIONS = Map.of(
            QUENCHING_BREATH, new Definition(ImmersivePresence.SMITHING, PowerTier.MARK, 60 * 20, 180 * 20),
            TANNERS_RHYTHM, new Definition(ImmersivePresence.TANNING, PowerTier.MARK, 120 * 20, 240 * 20),
            LAPIDARY_TRANCE, new Definition(ImmersivePresence.JEWELRY, PowerTier.MARK, 90 * 20, 180 * 20),
            RUNEBINDERS_FOCUS, new Definition(ImmersivePresence.ENCHANTING, PowerTier.SEAL, 90 * 20, 300 * 20));

    /** The four ids in catalogue order. */
    public static final List<String> ORDER = List.of(QUENCHING_BREATH, TANNERS_RHYTHM, LAPIDARY_TRANCE, RUNEBINDERS_FOCUS);

    /** Why a Power cannot work right now. */
    private ImmersivePowers() {
    }

    @Nullable
    public static Definition definition(@Nullable String id) {
        return id == null ? null : DEFINITIONS.get(id);
    }

    public static int defaultIcdTicks(String id) {
        Definition definition = definition(id);
        return definition == null ? 0 : definition.icdTicks();
    }

    public static boolean owns(@Nullable Power power) {
        return power != null && DEFINITIONS.containsKey(power.getName());
    }

    /**
     * The Artisan Powers are registered on every install so a save that holds one keeps resolving it;
     * on this edition they are never available, because the Immersive series has no NeoForge 1.21.1
     * release ({@code PowerAvailability} reports {@code OMITTED_INTEGRATION}).
     */
    public static String reason(@Nullable Power power) {
        return power != null && owns(power) ? com.otectus.runicskills.integration.OmittedIntegrations.IMMERSIVE.reason() : "";
    }
}
