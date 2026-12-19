package com.otectus.runicskills.common.util;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Registers event listeners under NeoForge's event-bus rules.
 *
 * <p>Forge's bus accepted an object with no {@code @SubscribeEvent} methods, and an object whose
 * class also declared static listeners; NeoForge's bus 8 throws {@code IllegalArgumentException} for
 * both. Runic Skills registers optional-mod adapters by presence alone (their toggles are read live at
 * every entry point), and some of those adapters only install hooks and have no listener at all, so a
 * plain {@code register} would turn "this adapter has nothing to subscribe" into a crash during mod
 * construction. This registers an object only when it has instance listeners and a class only when it
 * has static ones, which is exactly the set Forge used to pick up.
 */
public final class EventListeners {
    private EventListeners() {}

    /** Registers {@code listener}'s instance listeners; returns {@code false} when it has none. */
    public static boolean register(IEventBus bus, Object listener) {
        if (listener instanceof Class<?> type) {
            if (!declares(type, true)) return false;
            bus.register(type);
            return true;
        }
        if (!declares(listener.getClass(), false)) return false;
        bus.register(listener);
        return true;
    }

    /** Whether {@code type} declares a {@code @SubscribeEvent} method of the given staticness. */
    public static boolean declares(Class<?> type, boolean statics) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.isAnnotationPresent(SubscribeEvent.class)
                    && Modifier.isStatic(method.getModifiers()) == statics) {
                return true;
            }
        }
        return false;
    }
}
