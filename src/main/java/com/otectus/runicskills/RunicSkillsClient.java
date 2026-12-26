package com.otectus.runicskills;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.runicskills.client.capability.ClientCapabilityAccess;
import com.otectus.runicskills.client.config.YaclConfigUiBuilder;
import com.otectus.runicskills.client.gui.OverlayNoticeGui;
import com.otectus.runicskills.client.gui.OverlayPowerProcGui;
import com.otectus.runicskills.client.gui.OverlaySkillGui;
import com.otectus.runicskills.client.gui.OverlayTitleGui;
import com.otectus.runicskills.client.screen.RunicSkillsScreen;
import com.otectus.runicskills.client.integration.LegendaryTabsClientIntegration;
import com.otectus.runicskills.integration.CustomNpcsIntegration;
import com.otectus.runicskills.integration.L2TabsIntegration;
import com.otectus.runicskills.integration.LegendaryTabsIntegration;
import com.otectus.runicskills.client.event.RegistryClientEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.minecraft.resources.ResourceLocation;
import com.otectus.runicskills.client.network.ClientPayloadHandlers;
import com.otectus.runicskills.common.util.EventListeners;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;

/**
 * The client entrypoint: FML constructs this alongside {@link RunicSkills} on a physical client only,
 * so nothing it names is ever loaded by a dedicated server.
 */
@Mod(value = RunicSkills.MOD_ID, dist = Dist.CLIENT)
public class RunicSkillsClient {
    public static Minecraft client = Minecraft.getInstance();
    public static KeyMapping OPEN_RUNICSKILLS_SCREEN = new KeyMapping("key.runicskills.open_skills", InputConstants.Type.KEYSYM, 89, "key.runicskills.title");

    /**
     * Opens the Powers panel.
     *
     * <p>{@code PowersScreen} — roughly 15 KB of UI with twelve translation keys, and the only
     * place a player can equip Marks, Seals and a Crown — shipped with no entry point at all: the
     * keybind its own documentation described was never registered, so the screen was unreachable
     * dead code (RS-023). Unbound by default so it cannot collide with an existing binding in a
     * large pack; players assign it in Controls.
     */
    public static KeyMapping OPEN_RUNICSKILLS_POWERS = new KeyMapping("key.runicskills.open_powers", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.runicskills.title");

    public RunicSkillsClient(IEventBus modBus, ModContainer container) {
        // Clientbound payload handling lives on this side of the boundary (see ClientboundDispatch).
        ClientPayloadHandlers.install();
        // Route the in-game config screen through YaclConfigUiBuilder. The method reference keeps YACL
        // types out of this class's constant pool: if YACL is absent this still verifies, and
        // YaclConfigUiBuilder.buildScreen catches the LinkageError and returns YaclUnavailableScreen,
        // a vanilla screen that points the player at the log instead of a silent no-op button.
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (mod, parent) -> YaclConfigUiBuilder.buildScreen(Minecraft.getInstance(), parent));
    }

    @EventBusSubscriber(modid = RunicSkills.MOD_ID, value = {Dist.CLIENT})
    public static class ClientForgeEvents {

        /**
         * Drops the server's configuration when the connection ends.
         *
         * <p>While connected, every gameplay read resolves to the server's values (see
         * {@code GameplayConfigSnapshot}). Keeping them afterwards would carry the last server's
         * perk gates, budgets and disabled-content lists into the config screen and into whatever
         * singleplayer world the player opens next.
         */
        @SubscribeEvent
        public static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            com.otectus.runicskills.config.snapshot.GameplayConfigSnapshot.clear();
            com.otectus.runicskills.handler.HandlerSkill.clearClient();
            com.otectus.runicskills.client.tooltip.StackRequirementTooltip.clear();
            com.otectus.runicskills.network.packet.client.ConfigSyncCP.clearPending();
            com.otectus.runicskills.integration.common.IntegrationRuntime.disconnect();
            com.otectus.runicskills.registry.availability.Availability.disconnect();
            com.otectus.runicskills.registry.skill.SkillVisualsManager.clearClient();
            com.otectus.runicskills.client.core.SkillVisualAssets.clear();
            // Proc presentation is per-session too: coalescing keys reference entity ids from the
            // world being left, and a HUD card outliving its world would name a Power the next
            // world may not even register.
            com.otectus.runicskills.client.vfx.PowerProcVfxManager.reset();
        }

        @SubscribeEvent
        public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            if (RunicSkillsClient.client.player == null || RunicSkillsClient.client.level == null) return;
            if (RunicSkillsClient.client.isPaused()) return;
            com.otectus.runicskills.common.capability.SkillCapability local =
                    com.otectus.runicskills.common.capability.SkillCapability.getLocal();
            if (local != null) {
                local.tickCooldowns();
            }
        }

        @SubscribeEvent
        public static void checkKeyboard(InputEvent.Key event) {
            if (RunicSkillsClient.client.player == null || RunicSkillsClient.client.level == null) return;
            if (RunicSkillsClient.OPEN_RUNICSKILLS_SCREEN.consumeClick()) {
                toggle(RunicSkillsScreen.class, RunicSkillsScreen::new);
            }
            if (RunicSkillsClient.OPEN_RUNICSKILLS_POWERS.consumeClick()) {
                toggle(com.otectus.runicskills.client.screen.PowersScreen.class,
                        com.otectus.runicskills.client.screen.PowersScreen::new);
            }
        }

        /**
         * Opens {@code screenType}, or closes it if it is already the active screen.
         *
         * <p>The keybind previously only ever opened, so the key that brought the panel up did
         * nothing to dismiss it — inconsistent with vanilla's {@code E} and with every other
         * inventory-style screen in the game (RS-195).
         */
        private static void toggle(Class<? extends net.minecraft.client.gui.screens.Screen> screenType,
                                   java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> factory) {
            if (screenType.isInstance(RunicSkillsClient.client.screen)) {
                RunicSkillsClient.client.setScreen(null);
            } else {
                RunicSkillsClient.client.setScreen(factory.get());
            }
        }
    }

    @EventBusSubscriber(modid = RunicSkills.MOD_ID, value = {Dist.CLIENT})
    public static class ClientProxy {
        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent event) {
            ClientCapabilityAccess.register();
            EventListeners.register(NeoForge.EVENT_BUS, new RegistryClientEvents());
            // Tick subscribers stay on the game bus; rendering is wired through RegisterGuiLayersEvent below.
            EventListeners.register(NeoForge.EVENT_BUS, OverlaySkillGui.INSTANCE);
            EventListeners.register(NeoForge.EVENT_BUS, OverlayTitleGui.INSTANCE);
            EventListeners.register(NeoForge.EVENT_BUS, OverlayNoticeGui.INSTANCE);
            EventListeners.register(NeoForge.EVENT_BUS, OverlayPowerProcGui.INSTANCE);

            // Export CustomNPCs destinations first, then register L2 wrappers, then let
            // Legendary Tabs gather them. One main-thread job makes this order explicit;
            // the facades keep optional types out of ClientProxy's constant pool.
            event.enqueueWork(() -> {
                CustomNpcsIntegration.registerClientTabs();
                L2TabsIntegration.registerClientTab();
                LegendaryTabsIntegration.registerClientTab();
            });

        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(RunicSkillsClient.OPEN_RUNICSKILLS_SCREEN);
            event.register(RunicSkillsClient.OPEN_RUNICSKILLS_POWERS);
        }

        /**
         * The HUD overlays, as named GUI layers drawn above the hotbar: the same position as on the
         * Forge line, where they were overlays registered above {@code VanillaGuiOverlay.HOTBAR}. Layer
         * ids keep the Forge overlay names, so resource packs and other mods can order around them.
         */
        @SubscribeEvent
        public static void registerOverlays(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.HOTBAR, layer("skill_overlay"), OverlaySkillGui.INSTANCE);
            event.registerAbove(VanillaGuiLayers.HOTBAR, layer("title_overlay"), OverlayTitleGui.INSTANCE);
            event.registerAbove(VanillaGuiLayers.HOTBAR, layer("notice_overlay"), OverlayNoticeGui.INSTANCE);
            event.registerAbove(VanillaGuiLayers.HOTBAR, layer("power_proc_overlay"), OverlayPowerProcGui.INSTANCE);
            event.registerAbove(VanillaGuiLayers.HOTBAR, layer("guard_overlay"), com.otectus.runicskills.client.gui.OverlayGuardGui.INSTANCE);
        }

        private static ResourceLocation layer(String path) {
            return ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, path);
        }

        @SubscribeEvent
        public static void loadComplete(FMLLoadCompleteEvent event) {
            // Every mod's FMLClientSetupEvent (and its enqueued main-thread work) has
            // finished, so every tab registered through the Java API is now in
            // TabsMenu.tabsScreens. Mirror the InventoryScreen strip onto RunicSkillsScreen
            // so the Skills page shows the same tabs, in the same order, at the same
            // horizontal anchor. Wrapped in enqueueWork to stay on the main/client thread
            // where the map is otherwise mutated.
            //
            // This is the pre-world pass only. Legendary Tabs 2.0 seeds the rest of its
            // screen registry — and fans its inventory tab across it — from
            // TabRegistry.reloadTabs(), which first runs on world join and again on every
            // /reload. The ScreenEvent.Init.Pre listener registered above is what covers
            // everything that appears after this point.
            if (LegendaryTabsIntegration.isNativeTabsActive()) {
                event.enqueueWork(LegendaryTabsClientIntegration::synchronizeTabStripAcrossScreens);
            }
        }
    }
}
