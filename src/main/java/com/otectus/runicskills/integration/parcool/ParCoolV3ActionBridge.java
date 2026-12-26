package com.otectus.runicskills.integration.parcool;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolActionCatalog;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.ParCoolSkillTreeModel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime bridge for ParCool 3.4.3.3-NF ({@link ParCoolPresence.Profile#V3_VERIFIED}).
 *
 * <p>Deliberately free of static {@code com.alrex.parcool} imports so the main compile classpath
 * can stay pinned to ParCool 4.0.2.0 without two incompatible ParCool jars ever sharing a
 * classpath. All hot-path reflection handles are resolved once and cached.
 */
public final class ParCoolV3ActionBridge {

    private static volatile MethodHandle getActionInfoHandle;
    private static volatile MethodHandle entryActionHandle;
    private static volatile MethodHandle entryTypeHandle;
    private static volatile boolean pkHandlesResolved;
    private static volatile boolean entryHandlesResolved;

    private ParCoolV3ActionBridge() {
    }

    public static boolean isIntegrationEnabled() {
        return ParCoolPresence.isV3Supported()
                && HandlerCommonConfig.HANDLER.instance().enableParCoolIntegration;
    }

    public static void bindParkourabilityOwner(@Nullable Player player, @Nullable Object parkourability) {
        if (player == null || parkourability == null) return;
        ensureParkourabilityHandles(parkourability.getClass());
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
            return true;
        }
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
     * Filters incoming ParCool 3.4.3.3-NF {@code ActionStatePayload.states} entries on the server
     * main thread inside {@code processPlayer(Player)}, before server state mutation and before
     * {@code ActionSynchronizationBroadcaster.onTick} broadcasts queued payloads to other clients.
     *
     * <p>{@code Finish} entries are always preserved so in-flight actions terminate cleanly when a
     * perk or parent prerequisite is disabled mid-move.
     */
    public static List<Object> filterNeoForgeServerStates(Player sender, @Nullable List<Object> states) {
        if (states == null || states.isEmpty()) return List.of();
        if (!isIntegrationEnabled() || !HandlerCommonConfig.HANDLER.instance().enableParCoolActionGating) {
            return states;
        }

        boolean allAllowed = true;
        List<Object> kept = null;
        for (int i = 0; i < states.size(); i++) {
            Object entry = states.get(i);
            boolean allow = isPayloadEntryAllowed(sender, entry);
            if (!allow) {
                if (allAllowed) {
                    allAllowed = false;
                    kept = new ArrayList<>(states.size());
                    for (int j = 0; j < i; j++) {
                        kept.add(states.get(j));
                    }
                }
            } else if (!allAllowed && kept != null) {
                kept.add(entry);
            }
        }
        return allAllowed ? states : (kept == null ? List.of() : List.copyOf(kept));
    }

    private static boolean isPayloadEntryAllowed(Player sender, @Nullable Object entry) {
        if (entry == null) return false;
        ensureEntryHandles(entry.getClass());
        MethodHandle typeGetter = entryTypeHandle;
        MethodHandle actionGetter = entryActionHandle;
        if (typeGetter == null || actionGetter == null) return true;
        try {
            Object type = typeGetter.invoke(entry);
            if (type instanceof Enum<?> e && "Finish".equals(e.name())) {
                return true;
            }
            Object actionCls = actionGetter.invoke(entry);
            if (actionCls instanceof Class<?> cls) {
                return canUseAction(sender, cls);
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    /**
     * Server-safe check for whether ParCool 3.4.3.3-NF's server config forces an external stamina
     * pool ({@code HUNGER}, {@code PARAGLIDER}, {@code EPIC_FIGHT}). In {@code NONE} (unforced) or
     * {@code PARCOOL} mode, players using ParCool's native stamina consume {@code parcool:max_stamina}
     * and {@code parcool:stamina_recovery}.
     */
    public static boolean usesParCoolStamina() {
        try {
            Class<?> serverCfgCls = Class.forName("com.alrex.parcool.config.ParCoolConfig$Server");
            Object serverCfg = serverCfgCls.getMethod("getInstance").invoke(null);
            if (serverCfg != null) {
                Field staminaField = serverCfgCls.getField("StaminaType");
                Object enumVal = staminaField.get(serverCfg);
                if (enumVal != null) {
                    Object selected = enumVal.getClass().getMethod("get").invoke(enumVal);
                    if (selected instanceof Enum<?> e) {
                        // NONE = not forced by server (defaults to PARCOOL unless client requests otherwise)
                        return "PARCOOL".equals(e.name()) || "NONE".equals(e.name());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean usesParCoolStaminaForUi() {
        if (!usesParCoolStamina()) {
            return false;
        }
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return true;
        }
        try {
            Class<?> clientCfgCls = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client");
            Object clientCfg = clientCfgCls.getMethod("getInstance").invoke(null);
            if (clientCfg != null) {
                Field staminaField = clientCfgCls.getField("StaminaType");
                Object enumVal = staminaField.get(clientCfg);
                if (enumVal != null) {
                    Object selected = enumVal.getClass().getMethod("get").invoke(enumVal);
                    if (selected instanceof Enum<?> e) {
                        return "PARCOOL".equals(e.name());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    private static void ensureParkourabilityHandles(Class<?> pkClass) {
        if (pkHandlesResolved) return;
        synchronized (ParCoolV3ActionBridge.class) {
            if (pkHandlesResolved) return;
            try {
                getActionInfoHandle = MethodHandles.publicLookup().unreflect(pkClass.getMethod("getActionInfo"));
            } catch (ReflectiveOperationException ignored) {
            } finally {
                pkHandlesResolved = true;
            }
        }
    }

    private static void ensureEntryHandles(Class<?> entryClass) {
        if (entryHandlesResolved) return;
        synchronized (ParCoolV3ActionBridge.class) {
            if (entryHandlesResolved) return;
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                entryActionHandle = lookup.unreflect(entryClass.getMethod("action"));
                entryTypeHandle = lookup.unreflect(entryClass.getMethod("type"));
            } catch (ReflectiveOperationException ignored) {
            } finally {
                entryHandlesResolved = true;
            }
        }
    }
}
