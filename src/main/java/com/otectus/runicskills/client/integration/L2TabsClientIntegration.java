package com.otectus.runicskills.client.integration;

import com.otectus.runicskills.client.gui.InventoryTabLayout.Rect;
import com.otectus.runicskills.client.gui.TabRunicSkills;
import com.otectus.runicskills.client.integration.NativeInventoryTabs.Destination;
import com.otectus.runicskills.client.screen.RunicSkillsScreen;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.integration.l2tabs.L2TabsRegistration;
import dev.xkmc.l2tabs.init.L2Tabs;
import dev.xkmc.l2tabs.init.data.L2TabsConfig;
import dev.xkmc.l2tabs.tabs.core.FloatingButton;
import dev.xkmc.l2tabs.tabs.core.TabBase;
import dev.xkmc.l2tabs.tabs.core.TabManager;
import dev.xkmc.l2tabs.tabs.core.TabToken;
import dev.xkmc.l2tabs.tabs.inventory.InvTabData;
import dev.xkmc.l2tabs.tabs.inventory.ScreenWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Optional, client-only L2 adapter. No class outside this adapter links the two tab APIs.
 *
 * <p>Written against L2Tabs 3.0.6 (inside L2Library 3.0.10 for NeoForge 1.21.1). What changed from the
 * 0.3 API the Forge line used: a tab is a registry entry ({@link L2TabsRegistration}, registered on both
 * sides) rather than a client-side {@code TabRegistry} call; tabs and managers are typed by their group
 * ({@link InvTabData} for the inventory strip); a tab's icon and order come from data maps rather than
 * from the tab; and a manager is built over an {@code ITabScreen}, which {@link ScreenWrapper#of} makes
 * for any screen. The behaviour on top is the 1.20.1 one: the Skills screen joins the strip, the
 * CustomNPCs destinations are hosted as L2 tabs when both are installed, and L2's own destinations are
 * exported to Legendary Tabs when that is the primary strip.
 */
public final class L2TabsClientIntegration {
    private static final Map<String, TabToken<InvTabData, ?>> BRIDGED = new LinkedHashMap<>();
    private static final Map<TabToken<?, ?>, String> EXPORTED_IDS = new IdentityHashMap<>();
    private static final Set<Class<?>> SHARED_SCREENS = new LinkedHashSet<>();
    private static TabToken<InvTabData, ?> skills;
    private static Field previousPage;
    private static Field nextPage;
    private static boolean pagingFieldsFailed;

    private L2TabsClientIntegration() {}

    @SuppressWarnings("unchecked")
    public static void registerTab() {
        L2TabsRegistration.provideFactory(L2TabsRegistration.SKILLS,
                () -> (TabToken.TabFactory<InvTabData, TabRunicSkills>) TabRunicSkills::new);
        skills = (TabToken<InvTabData, ?>) L2TabsRegistration.token(L2TabsRegistration.SKILLS);
        bridge("customnpcs:factions", L2TabsRegistration.CUSTOMNPCS_FACTIONS);
        bridge("customnpcs:quests", L2TabsRegistration.CUSTOMNPCS_QUESTS);
        SHARED_SCREENS.add(InventoryScreen.class);
        SHARED_SCREENS.add(RunicSkillsScreen.class);
        addScreen("dev.xkmc.l2tabs.tabs.contents.AttributeScreen");
        addScreen("dev.xkmc.l2tabs.compat.common.CuriosListScreen");
        addScreen("top.theillusivec4.curios.client.gui.CuriosScreen");
        registerTextScreenPanel();
        NativeInventoryTabs.registerStrip("l2tabs", L2TabsClientIntegration::hasNativeStrip,
                L2TabsClientIntegration::controls);
        NeoForge.EVENT_BUS.register(L2TabsClientIntegration.class);
    }

    /** Hosts one CustomNPCs destination as an L2 tab, when its token was registered. */
    @SuppressWarnings("unchecked")
    private static void bridge(String destinationId, String tokenId) {
        Object token = L2TabsRegistration.token(tokenId);
        if (token == null) return;
        L2TabsRegistration.provideFactory(tokenId, () -> (TabToken.TabFactory<InvTabData, DestinationTab>)
                (index, value, manager, title) -> new DestinationTab(index, value, manager, title, destinationId));
        BRIDGED.put(destinationId, (TabToken<InvTabData, ?>) token);
    }

    /** Skills and CustomNPCs do not create an L2 manager themselves. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        TabToken<InvTabData, ?> selected = selectedBridge(screen);
        boolean onlyCurios = ModList.get().isLoaded("curios") && L2TabsConfig.CLIENT.showTabsOnlyCurio.get();
        if (selected != null && !onlyCurios && tabs(screen).isEmpty()) {
            new TabManager<>(ScreenWrapper.of(screen), new InvTabData()).init(event::addListener, selected);
        }
        anchorBridgeScreens(screen);
        if (!tabs(screen).isEmpty()) SHARED_SCREENS.add(screen.getClass());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        anchorBridgeScreens(event.getScreen());
        for (TabBase<?, ?> tab : tabs(event.getScreen())) {
            if (tab instanceof DestinationTab bridge) bridge.updateVisibility();
        }
    }

    /**
     * Supplies Legendary Tabs with filtered L2 destinations, including addons. Called explicitly
     * before Legendary builds its widgets, so event order cannot lose the first screen's bridge.
     * Token factories and navigation remain authoritative in L2.
     */
    public static void synchronizeDestinations(Screen screen) {
        if (screen == null) return;
        if (!tabs(screen).isEmpty()) SHARED_SCREENS.add(screen.getClass());
        Set<Class<?>> screens = new LinkedHashSet<>(SHARED_SCREENS);
        for (Destination destination : NativeInventoryTabs.destinations()) {
            if (!destination.id().startsWith("l2tabs:")) screens.addAll(destination.screens());
        }
        NativeInventoryTabs.unregisterPrefix("l2tabs:");
        TabManager<InvTabData> manager = new TabManager<>(ScreenWrapper.of(screen), new InvTabData());
        List<TabToken<InvTabData, ?>> tokens = manager.token.getTabs();
        for (int index = 0; index < tokens.size(); index++) {
            TabToken<InvTabData, ?> token = tokens.get(index);
            if (token == skills || BRIDGED.containsValue(token)) continue;
            TabBase<InvTabData, ?> nativeTab = token.create(index, manager);
            // The primary provider already supplies Inventory. Keep one inventory button.
            if (nativeTab.getClass().getName().equals("dev.xkmc.l2tabs.tabs.contents.TabInventory")) continue;
            String id = EXPORTED_IDS.computeIfAbsent(token, value -> {
                String key = value.title.getContents() instanceof TranslatableContents text
                        ? text.getKey() : nativeTab.getClass().getName();
                return "l2tabs:" + key + ":" + EXPORTED_IDS.size();
            });
            ItemStack icon = icon(token);
            // L2's Curios tab supplies no item and draws a texture itself. The shared item-only
            // bridge needs an equipment icon rather than an empty clickable tab.
            if (icon.isEmpty()) icon = new ItemStack(Items.LEATHER_CHESTPLATE);
            ItemStack exportedIcon = icon;
            String nativeClass = nativeTab.getClass().getName();
            NativeInventoryTabs.register(new Destination(id, exportedIcon::copy, token.title,
                    () -> open(token), current -> selected(token, nativeClass, current),
                    () -> L2TabsConfig.CLIENT.showTabs.get() && new InvTabData().getTabs().contains(token), screens));
        }
    }

    /**
     * The tab's icon as L2Tabs itself resolves it: the {@code l2tabs:icon} data map entry on the
     * tab's registry holder (the 0.3 API kept an ItemStack on the tab instead). Empty without one.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ItemStack icon(TabToken<?, ?> token) {
        try {
            var registry = (net.minecraft.core.Registry) L2Tabs.TABS.reg();
            net.minecraft.core.Holder holder = registry.wrapAsHolder(token);
            Object item = holder.getData(L2Tabs.ICON.reg());
            return item instanceof net.minecraft.world.item.Item value ? new ItemStack(value) : ItemStack.EMPTY;
        } catch (RuntimeException exception) {
            return ItemStack.EMPTY;
        }
    }

    private static void open(TabToken<InvTabData, ?> token) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) return;
        TabManager<InvTabData> manager = new TabManager<>(ScreenWrapper.of(screen), new InvTabData());
        List<TabToken<InvTabData, ?>> tokens = manager.token.getTabs();
        int index = tokens.indexOf(token);
        if (index < 0) return;
        token.create(index, manager).onTabClicked();
    }

    private static boolean selected(TabToken<?, ?> token, String tabClass, Screen screen) {
        for (TabBase<?, ?> tab : tabs(screen)) {
            if (tab.manager.selected == token) return true;
        }
        // Legendary initializes before L2's Init.Post. Recognize the built-in target identities
        // so their very first widget already has the correct selected state.
        return (tabClass.equals("dev.xkmc.l2tabs.tabs.contents.TabAttributes")
                && screen.getClass().getName().equals("dev.xkmc.l2tabs.tabs.contents.AttributeScreen"))
                || (tabClass.equals("dev.xkmc.l2tabs.compat.common.TabCurios")
                && screen.getClass().getName().equals("dev.xkmc.l2tabs.compat.common.CuriosListScreen"));
    }

    private static TabToken<InvTabData, ?> selectedBridge(Screen screen) {
        if (screen instanceof RunicSkillsScreen) return skills;
        for (Destination destination : NativeInventoryTabs.destinations()) {
            TabToken<InvTabData, ?> token = BRIDGED.get(destination.id());
            if (token != null && destination.enabled().getAsBoolean()
                    && destination.selected().test(screen)) return token;
        }
        return null;
    }

    /** L2 assumes a centered 176x166 panel for unknown Screens; Skills is 194 pixels tall. */
    private static void anchorBridgeScreens(Screen screen) {
        if (selectedBridge(screen) == null) return;
        Rect panel = NativeInventoryTabs.panel(screen);
        if (panel == null) return;
        for (AbstractWidget widget : controls(screen)) {
            if (!(widget instanceof FloatingButton floating)) continue;
            int x;
            int y;
            if (widget instanceof TabBase<?, ?> tab) {
                int index = tab.index;
                // The first L2 page has six tabs. Later pages reserve slot zero for Back.
                int slot = index < 6 ? index : 1 + (index - 6) % 5;
                x = slot * 26;
                y = -28;
            } else {
                x = widget.getMessage().getString().equals("<") ? 3 : 159;
                y = -23;
            }
            floating.setXRef(() -> currentPanel(screen, panel).x(), x);
            floating.setYRef(() -> currentPanel(screen, panel).y(), y);
            // BackgroundRendered may run before FloatingButton evaluates its suppliers. Input
            // before the first frame must also match the eventual painted position.
            floating.setX(panel.x() + x);
            floating.setY(panel.y() + y);
        }
    }

    private static Rect currentPanel(Screen screen, Rect fallback) {
        Rect panel = NativeInventoryTabs.panel(screen);
        return panel == null ? fallback : panel;
    }

    public static boolean hasNativeStrip(Screen screen) {
        if (skills == null) return false;
        // Skills may be on another page or explicitly hidden in L2's preferences. Demand an
        // actual visible manager strip instead of undoing that choice with a duplicate fallback.
        return tabs(screen).stream().anyMatch(tab -> NativeInventoryTabs.onScreen(tab, screen));
    }

    /** Includes precisely the manager's paging controls, without hiding unrelated widgets. */
    public static List<AbstractWidget> controls(Screen screen) {
        List<AbstractWidget> controls = new ArrayList<>();
        Set<TabManager<?>> managers = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (TabBase<?, ?> tab : tabs(screen)) {
            controls.add(tab);
            managers.add(tab.manager);
        }
        if (managers.isEmpty() || pagingFieldsFailed) return controls;
        try {
            if (previousPage == null) {
                previousPage = TabManager.class.getDeclaredField("left");
                nextPage = TabManager.class.getDeclaredField("right");
                previousPage.setAccessible(true);
                nextPage.setAccessible(true);
            }
            for (TabManager<?> manager : managers) {
                if (previousPage.get(manager) instanceof AbstractWidget previous) controls.add(previous);
                if (nextPage.get(manager) instanceof AbstractWidget next) controls.add(next);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            pagingFieldsFailed = true;
            LogOnce.warnOnce("l2tabs:paging-controls",
                    "Runic Skills could not inspect L2 Tabs paging controls: {}", exception.toString());
        }
        return controls;
    }

    private static List<TabBase<?, ?>> tabs(Screen screen) {
        List<TabBase<?, ?>> tabs = new ArrayList<>();
        for (var listener : screen.children()) {
            if (listener instanceof TabBase<?, ?> tab) tabs.add(tab);
        }
        return tabs;
    }

    private static void addScreen(String name) {
        try {
            SHARED_SCREENS.add(Class.forName(name, false, L2TabsClientIntegration.class.getClassLoader()));
        } catch (ClassNotFoundException | LinkageError ignored) {
            // Curios is optional even when L2 Tabs is installed.
        }
    }

    private static void registerTextScreenPanel() {
        try {
            Class<?> type = Class.forName("dev.xkmc.l2tabs.tabs.contents.BaseTextScreen", false,
                    L2TabsClientIntegration.class.getClassLoader());
            Field left = type.getField("leftPos");
            Field top = type.getField("topPos");
            Field width = type.getField("imageWidth");
            Field height = type.getField("imageHeight");
            NativeInventoryTabs.registerPanel(type, screen -> {
                try {
                    return new Rect(left.getInt(screen), top.getInt(screen),
                            width.getInt(screen), height.getInt(screen));
                } catch (IllegalAccessException exception) {
                    return null;
                }
            });
        } catch (ReflectiveOperationException | LinkageError exception) {
            LogOnce.warnOnce("l2tabs:text-panel",
                    "Runic Skills could not inspect L2 Tabs panel geometry: {}", exception.toString());
        }
    }

    /** A CustomNPCs destination hosted in L2's strip; its icon is the destination's own item. */
    private static final class DestinationTab extends TabBase<InvTabData, DestinationTab> {
        private final String destinationId;

        private DestinationTab(int index, TabToken<InvTabData, DestinationTab> token, TabManager<InvTabData> manager,
                               Component title, String destinationId) {
            super(index, token, manager, title);
            this.destinationId = destinationId;
        }

        private Destination destination() {
            for (Destination destination : NativeInventoryTabs.destinations()) {
                if (destination.id().equals(destinationId)) return destination;
            }
            return null;
        }

        @Override
        public void onTabClicked() {
            Destination destination = destination();
            if (destination != null && destination.enabled().getAsBoolean()) destination.open().run();
        }

        @Override
        protected void renderIcon(net.minecraft.client.gui.GuiGraphics graphics) {
            Destination destination = destination();
            if (destination == null) return;
            token.getType().drawIcon(graphics, getX(), getY(), destination.icon().get());
        }

        private void updateVisibility() {
            Destination destination = destination();
            this.visible = this.page == this.manager.tabPage && destination != null && destination.enabled().getAsBoolean();
            this.active = this.visible;
        }
    }
}
