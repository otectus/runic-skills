package com.otectus.runicskills.integration.immersive;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerDispatch;
import com.otectus.runicskills.registry.powers.PowerTier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.RegistryObject;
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
    public enum Unavailable {
        /** {@code enableImmersivePowers} is off, or the owning mod's integration switch is off. */
        DISABLED_BY_CONFIG,
        /** The owning mod is not installed or its bootstrap did not activate. */
        MISSING_CAPABILITY
    }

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

    /** Null when the Power is not one of ours or is fully available. */
    @Nullable
    public static Unavailable unavailable(@Nullable Power power) {
        Definition definition = power == null ? null : definition(power.getName());
        if (definition == null) return null;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!cfg.enableImmersivePowers) return Unavailable.DISABLED_BY_CONFIG;
        if (!ImmersivePresence.isLoaded(definition.modId())) return Unavailable.MISSING_CAPABILITY;
        if (!ImmersiveCompatibilityStatus.isActive(definition.modId())) {
            ImmersiveCompatibilityStatus.Row row = ImmersiveCompatibilityStatus.row(definition.modId());
            return row.state() == ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG
                    ? Unavailable.DISABLED_BY_CONFIG : Unavailable.MISSING_CAPABILITY;
        }
        return null;
    }

    // ── shared window mechanics for the dispatchers ──────────────────────────────────────────────

    /** The server tick clock the windows and cooldowns are measured in. */
    public static long now(ServerPlayer player) {
        return player.getServer() == null ? 0L : player.getServer().getTickCount();
    }

    /** Whether the Power is equipped, eligible and switched on for this player. */
    public static boolean active(ServerPlayer player, @Nullable RegistryObject<Power> power) {
        return power != null && unavailable(power.get()) == null && PowerDispatch.isEquipped(player, power);
    }

    /** Opens the Power's window (a trigger happened). Nothing is announced yet: the proc fires when the window is used. */
    public static void openWindow(ServerPlayer player, RegistryObject<Power> power) {
        SkillCapability capability = SkillCapability.get(player);
        Definition definition = definition(power.get().getName());
        if (capability == null || definition == null) return;
        capability.setPowerWindow(power.get().getName(), now(player) + definition.windowTicks());
    }

    /** Whether the Power's window is open for this player. */
    public static boolean windowOpen(ServerPlayer player, @Nullable RegistryObject<Power> power) {
        if (!active(player, power)) return false;
        SkillCapability capability = SkillCapability.get(player);
        return capability != null && capability.isPowerWindowActive(power.get().getName(), now(player));
    }

    /**
     * Spends an open window: closes it, starts the cooldown and announces the proc. False when the
     * window was closed or the cooldown still running, in which case nothing changed.
     */
    public static boolean spendWindow(ServerPlayer player, RegistryObject<Power> power) {
        if (!windowOpen(player, power)) return false;
        long now = now(player);
        if (!PowerDispatch.checkAndStartCooldown(player, power.get(), now)) return false;
        SkillCapability capability = SkillCapability.get(player);
        if (capability != null) capability.setPowerWindow(power.get().getName(), 0);
        PowerDispatch.fireProc(player, power.get());
        return true;
    }
}
