package com.otectus.runicskills.integration;

import com.otectus.runicskills.RunicSkills;
import net.neoforged.fml.ModList;

import java.lang.reflect.InvocationTargetException;

public class L2TabsIntegration {

    private static final String CLIENT_INTEGRATION_CLASS =
            "com.otectus.runicskills.client.integration.L2TabsClientIntegration";
    /** Present only in the L2Tabs 3 API (tab groups); 0.3.x had a flat TabRegistry instead. */
    private static final String TAB_GROUP_DATA_CLASS =
            "dev.xkmc.l2tabs.tabs.inventory.InvTabData";
    private static final String REGISTRATION_CLASS =
            "com.otectus.runicskills.integration.l2tabs.L2TabsRegistration";

    private static volatile boolean nativeTabsActive;

    public static boolean isModLoaded() {
        return ModList.get().isLoaded("l2tabs");
    }

    private static volatile boolean registered;

    /**
     * Registers the Skills tab (and the CustomNPCs bridge tabs) in L2Tabs' tab registry, on both
     * sides, from the mod constructor. L2Tabs 3 resolves a tab's icon and order through synced data
     * maps, so its entries must exist on the server too; see {@code L2TabsRegistration}. Reflection
     * keeps L2Tabs' types out of this always-loaded class.
     */
    public static void registerCommon(net.neoforged.bus.api.IEventBus modBus) {
        if (!isModLoaded()) return;
        try {
            Class.forName(TAB_GROUP_DATA_CLASS, false, L2TabsIntegration.class.getClassLoader());
            Class.forName(REGISTRATION_CLASS).getMethod("register", net.neoforged.bus.api.IEventBus.class).invoke(null, modBus);
            registered = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            registered = false;
            RunicSkills.getLOGGER().warn("L2 Tabs is installed, but its tab registry is not the L2 Tabs 3 API Runic Skills "
                    + "was built against (3.0.6, in L2Library 3.0.10). The native L2 tab is disabled; the built-in strip is used.", e);
        }
    }

    /**
     * Loads and invokes the client-only integration without putting L2 Tabs API types in an
     * always-loaded class's constant pool. This method is called only from client setup.
     *
     * <p>Verified against L2 Tabs 3.0.6+7, bundled by L2Library 3.0.10. As an optional integration,
     * an incompatible version must disable only the native tab rather than crashing Minecraft's
     * deferred setup queue.</p>
     */
    public static void registerClientTab() {
        if (!isModLoaded() || !registered) {
            return;
        }

        try {
            // Probe before loading our typed adapter. Initialization is disabled because this is
            // only a capability check for the API against which the adapter was compiled.
            Class.forName(TAB_GROUP_DATA_CLASS, false, L2TabsIntegration.class.getClassLoader());

            Class<?> integration = Class.forName(CLIENT_INTEGRATION_CLASS);
            integration.getMethod("registerTab").invoke(null);
            nativeTabsActive = true;
        } catch (InvocationTargetException e) {
            nativeTabsActive = false;
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            RunicSkills.getLOGGER().warn(
                    "L2 Tabs is installed, but its Runic Skills tab could not be registered. " +
                            "Native L2 Tabs integration will be disabled; Minecraft will continue.",
                    cause
            );
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            nativeTabsActive = false;
            RunicSkills.getLOGGER().warn(
                    "L2 Tabs is installed, but its API is incompatible with Runic Skills " +
                            "(the L2 Tabs 3 API, 3.0.6 or newer, is expected). Native integration will be " +
                            "disabled; Minecraft will continue.",
                    e
            );
        }
    }

    /** Returns true only after the native Skills tab was registered successfully. */
    public static boolean isNativeTabsActive() {
        return nativeTabsActive;
    }
}
