package com.otectus.runicskills.integration.parcool;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolActionCatalog;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.ParCoolSkillTreeModel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;

import javax.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;

/**
 * Runtime bridge for ParCool 3.4.3.3 ({@link ParCoolPresence.Profile#V3_VERIFIED}).
 *
 * <p>Deliberately free of static {@code com.alrex.parcool} imports so the main compile classpath
 * can stay pinned to ParCool 4.0.2.0 without two incompatible ParCool jars ever sharing a
 * classpath. All hot-path reflection handles are resolved once and cached.
 */
public final class ParCoolV3ActionBridge {

    /** Byte code of {@code SyncActionStateMessage$DataType.Finish} in ParCool 3.4.3.3. */
    private static final byte DATA_TYPE_FINISH = 2;
    private static final int MAX_SYNC_ENTRY_BYTES = 1024;

    private static volatile MethodHandle getParkourabilityHandle;
    private static volatile MethodHandle getActionInfoHandle;
    private static volatile MethodHandle getActionFromIdHandle;
    private static volatile boolean handlesResolved;

    private ParCoolV3ActionBridge() {
    }

    public static boolean isIntegrationEnabled() {
        return ParCoolPresence.isV3Supported()
                && HandlerCommonConfig.HANDLER.instance().enableParCoolIntegration;
    }

    /**
     * Associates a ParCool 3.4.3.3 {@code Parkourability}'s per-player {@code ActionInfo} with its
     * owning {@link Player} whenever {@code Parkourability.get(Player)} returns.
     */
    public static void bindParkourabilityOwner(@Nullable Player player, @Nullable Object parkourability) {
        if (player == null || parkourability == null) return;
        ensureHandles(parkourability.getClass());
        MethodHandle infoGetter = getActionInfoHandle;
        if (infoGetter == null) return;
        try {
            Object actionInfo = infoGetter.invoke(parkourability);
            if (actionInfo instanceof ParCoolV3ActionInfoOwner owner) {
                owner.runicskills$bindOwner(player);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Evaluates whether {@code player} may start or continue {@code actionClass} on ParCool 3.4.3.3.
     *
     * <p>Called only AFTER native {@code ActionInfo.can(Class)} has already verified ParCool active
     * state, client action toggle, and server {@code ServerLimitation.isPermitted(Class)}, so Runic
     * gating strictly adds a progression condition and never grants a move native ParCool denies.
     */
    public static boolean canUseAction(@Nullable Player player, @Nullable Class<?> actionClass) {
        if (!isIntegrationEnabled()) return true;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!cfg.enableParCoolActionGating) return true;
        if (actionClass == null) return true;

        String simpleName = actionClass.getSimpleName();
        if (ParCoolSkillTreeModel.isV3UngatedActionClass(simpleName)) {
            return true;
        }
        String perkId = ParCoolSkillTreeModel.v3PerkIdForActionClassSimpleName(simpleName);
        if (perkId == null) {
            // Non-tree or third-party addon action: leave natively governed.
            return true;
        }
        // Fail closed when an ActionInfo has not yet been bound to a player so unlearned actions
        // cannot slip past before the first Parkourability.get(player) lookup.
        if (player == null) {
            return false;
        }
        return canUsePerkAction(player, perkId);
    }

    public static boolean canUsePerkAction(@Nullable Player player, String perkId) {
        if (!isIntegrationEnabled()) return true;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!cfg.enableParCoolActionGating) return true;
        if (player == null) return false;
        ParCoolActionCatalog.Entry entry = ParCoolActionCatalog.byPerkId(perkId);
        if (entry == null) return true;
        return ParCoolActionCatalog.isActionUnlocked(player, entry, cfg.parcoolEnforceSkillTreePrerequisites);
    }

    /**
     * Filters incoming ParCool 3.4.3.3 {@code SyncActionStateMessage} binary records on the server
     * main thread before server state mutation or broadcast to other clients.
     *
     * <p>{@code Finish} transitions ({@code typeCode == 2}) are always allowed through so an action
     * in progress when a perk or parent is revoked always terminates cleanly on the server and all
     * observers without leaving a stuck pose or server-side {@code FastRun}/{@code Dodge} flag.
     */
    public static byte[] filterForgeServerSyncBuffer(ServerPlayer sender, @Nullable byte[] raw) {
        if (raw == null || raw.length == 0) return raw;
        if (!isIntegrationEnabled() || !HandlerCommonConfig.HANDLER.instance().enableParCoolActionGating) {
            return raw;
        }
        Object parkourability = resolveParkourability(sender);
        MethodHandle actionById = getActionFromIdHandle;
        if (parkourability == null || actionById == null) {
            return raw;
        }

        ByteBuffer buf = ByteBuffer.wrap(raw);
        boolean allAllowed = true;
        ByteArrayOutputStream kept = null;

        while (buf.remaining() >= 7) {
            int entryStart = buf.position();
            short actionId = buf.getShort();
            byte typeCode = buf.get();
            int len = buf.getInt();
            if (len < 0 || len > MAX_SYNC_ENTRY_BYTES || buf.remaining() < len) {
                // Malformed tail: stop copying further records.
                allAllowed = false;
                if (kept == null) {
                    kept = new ByteArrayOutputStream(entryStart);
                    kept.write(raw, 0, entryStart);
                }
                break;
            }
            buf.position(buf.position() + len);
            int entryEnd = buf.position();

            boolean allowEntry = true;
            if (typeCode != DATA_TYPE_FINISH) {
                try {
                    Object action = actionById.invoke(parkourability, actionId);
                    if (action != null && !canUseAction(sender, action.getClass())) {
                        allowEntry = false;
                    }
                } catch (Throwable ignored) {
                }
            }

            if (!allowEntry) {
                if (allAllowed) {
                    allAllowed = false;
                    kept = new ByteArrayOutputStream(raw.length);
                    if (entryStart > 0) {
                        kept.write(raw, 0, entryStart);
                    }
                }
            } else if (!allAllowed && kept != null) {
                kept.write(raw, entryStart, entryEnd - entryStart);
            }
        }

        if (allAllowed) {
            return raw;
        }
        return kept == null ? new byte[0] : kept.toByteArray();
    }

    /**
     * Server-side check: ParCool 1.20.1-3.4.3.3 has no server-forced stamina-type enum; players
     * using {@code ParCoolStamina} consume {@code parcool:max_stamina} & {@code parcool:stamina_recovery},
     * while external stamina capabilities ({@code EpicFightStamina}, {@code HungerStamina}) ignore
     * those attributes without conflict.
     */
    public static boolean usesParCoolStamina() {
        return true;
    }

    /**
     * Client UI check: hides ParCool stamina passives when the local client configured ParCool
     * 3.4.3.3 to delegate stamina to {@code Hunger}, {@code EpicFight}, {@code Feathers}, or
     * {@code Paraglider} instead of {@code Default} ({@code ParCoolStamina}).
     */
    public static boolean usesParCoolStaminaForUi() {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return true;
        }
        try {
            Class<?> clientCfg = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client");
            Field staminaTypeField = clientCfg.getField("StaminaType");
            Object enumConfigValue = staminaTypeField.get(null);
            if (enumConfigValue != null) {
                Object selected = enumConfigValue.getClass().getMethod("get").invoke(enumConfigValue);
                if (selected instanceof Enum<?> e) {
                    return "Default".equals(e.name());
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    @Nullable
    private static Object resolveParkourability(Player player) {
        try {
            if (!handlesResolved) {
                Class<?> pkClass = Class.forName("com.alrex.parcool.common.capability.Parkourability");
                ensureHandles(pkClass);
            }
            MethodHandle getter = getParkourabilityHandle;
            return getter == null ? null : getter.invoke(player);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void ensureHandles(Class<?> pkClass) {
        if (handlesResolved) return;
        synchronized (ParCoolV3ActionBridge.class) {
            if (handlesResolved) return;
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                getParkourabilityHandle = lookup.unreflect(pkClass.getMethod("get", Player.class));
                getActionInfoHandle = lookup.unreflect(pkClass.getMethod("getActionInfo"));
                getActionFromIdHandle = lookup.unreflect(pkClass.getMethod("getActionFromID", short.class));
            } catch (ReflectiveOperationException ignored) {
            } finally {
                handlesResolved = true;
            }
        }
    }
}
