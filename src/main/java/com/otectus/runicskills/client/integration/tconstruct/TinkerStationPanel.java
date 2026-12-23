package com.otectus.runicskills.client.integration.tconstruct;

import com.otectus.runicskills.network.packet.client.WorkshopStatusCP;
import com.otectus.runicskills.network.packet.common.WorkshopFocusSP;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A small Runic strip beside a native Tinkers' screen: what the server would give you, and a way to
 * claim the workshop you are standing at.
 *
 * <p><b>No hard {@code slimeknights} dependency.</b> Native screens are recognised by simple class
 * name and any Mantle {@code MultiModuleScreen#getModuleAreas()} side panels (adjacent chests,
 * Tinker's Anvil tabs, info panels, add-on modules) are queried reflectively.
 *
 * <p><b>Unified layout (Issue #9).</b> {@link TinkerStationPanelLayout} computes one immutable
 * {@link TinkerStationPanelLayout.Layout} used simultaneously for the focus button's bounds, text
 * drawing coordinates, and JEI's extra-area exclusion rectangle. Resizing, status updates, and
 * quote updates recompute/refresh the active layout so visual bounds and hit-testing stay locked
 * together at every GUI scale.
 */
public final class TinkerStationPanel {

    private static final Set<String> STATION_SCREENS = Set.of(
            "TinkerStationScreen", "CraftingStationScreen", "PartBuilderScreen",
            "ModifierWorktableScreen", "MelterScreen", "HeatingStructureScreen",
            "AlloyerScreen", "ToolTableScreen");

    private static boolean focused;
    private static BlockPos controller = BlockPos.ZERO;
    private static int associations;
    private static int remainingTicks;
    private static long token;
    private static int bonusPercent;
    private static boolean automationRewards;
    private static String owner = "";
    private static BlockPos menuBlock = BlockPos.ZERO;
    private static byte menuKind = WorkshopStatusCP.MENU_NONE;

    private static int quoteMenuId = -1;
    private static String quoteKind = "";
    private static String quoteRecipe = "";
    private static ItemStack quotePreview = ItemStack.EMPTY;

    /** The tick the last status arrived on, so the countdown is derived locally. */
    private static long statusReceivedAt;

    private static WeakReference<AbstractContainerScreen<?>> activeScreen = new WeakReference<>(null);
    private static Button focusButton;
    private static TinkerStationPanelLayout.Layout activeLayout;
    private static int lastScreenWidth = -1;
    private static int lastScreenHeight = -1;

    private TinkerStationPanel() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.register(TinkerStationPanel.class);
    }

    /** Takes the server's latest word on this player's focus. */
    public static void acceptStatus(boolean isFocused, BlockPos focusController, int associationCount,
                                    int remaining, long currentToken, int bonus,
                                    boolean automation, String ownerName, BlockPos block,
                                    byte kind) {
        focused = isFocused;
        controller = focusController;
        associations = associationCount;
        remainingTicks = remaining;
        token = currentToken;
        bonusPercent = bonus;
        automationRewards = automation;
        owner = ownerName;
        menuBlock = block;
        menuKind = kind;
        Minecraft client = Minecraft.getInstance();
        statusReceivedAt = client.level == null ? 0L : client.level.getGameTime();
        refreshActiveControls();
    }

    /** Takes the server's latest quote for the station this player has open. */
    public static void acceptQuote(int menuId, long revision, String kind, String recipeId,
                                   ItemStack preview) {
        quoteMenuId = menuId;
        quoteKind = kind;
        quoteRecipe = recipeId;
        quotePreview = preview;
        refreshActiveControls();
    }

    /** Forgets everything. Called when the connection ends, like every other per-session cache. */
    public static void reset() {
        focused = false;
        controller = BlockPos.ZERO;
        associations = 0;
        remainingTicks = 0;
        token = 0L;
        bonusPercent = 0;
        automationRewards = false;
        owner = "";
        menuBlock = BlockPos.ZERO;
        menuKind = WorkshopStatusCP.MENU_NONE;
        quoteMenuId = -1;
        quoteKind = "";
        quoteRecipe = "";
        quotePreview = ItemStack.EMPTY;
        activeScreen = new WeakReference<>(null);
        focusButton = null;
        activeLayout = null;
        lastScreenWidth = -1;
        lastScreenHeight = -1;
    }

    /**
     * Returns the JEI exclusion rectangle currently reserved by this panel for {@code screen}, or
     * an empty list if {@code screen} is not the active Tinkers' station screen.
     */
    public static List<Rect2i> activeExclusionAreas(AbstractContainerScreen<?> screen) {
        if (screen == null || screen != activeScreen.get() || activeLayout == null) return List.of();
        TinkerStationPanelLayout.Rect bounds = activeLayout.panelBounds();
        if (bounds == null || bounds.isEmpty()) return List.of();
        return List.of(new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height()));
    }

    /** Adds the Focus button once the native screen has finished building its own widgets. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) {
            if (activeScreen.get() == event.getScreen()) {
                activeScreen = new WeakReference<>(null);
                focusButton = null;
                activeLayout = null;
            }
            return;
        }
        if (!isNativeScreen(screen)) {
            if (activeScreen.get() == screen) {
                activeScreen = new WeakReference<>(null);
                focusButton = null;
                activeLayout = null;
            }
            return;
        }
        activeScreen = new WeakReference<>(screen);
        focusButton = Button.builder(buttonLabel(), button -> onFocusPressed(screen))
                .bounds(0, 0, TinkerStationPanelLayout.DEFAULT_PANEL_WIDTH, TinkerStationPanelLayout.DEFAULT_BUTTON_HEIGHT)
                .build();
        recomputeLayout(screen);
        event.addListener(focusButton);
    }

    /** Draws the quote and focus lines using the exact same layout as the button and JEI exclusion. */
    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!isNativeScreen(screen)) return;
        if (activeScreen.get() != screen || focusButton == null || activeLayout == null) return;

        if (screen.width != lastScreenWidth || screen.height != lastScreenHeight) {
            recomputeLayout(screen);
        }

        // Refresh tooltip countdown on compact fallback so hover/keyboard focus always sees live ticks.
        if (activeLayout.compact()) {
            focusButton.setTooltip(buildTooltip(screen));
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int left = activeLayout.textX();
        int top = activeLayout.textY();
        int maxWidth = Math.max(24, activeLayout.textMaxWidth());
        for (Component line : lines(screen)) {
            String rendered = font.plainSubstrByWidth(line.getString(), maxWidth);
            if (rendered.length() < line.getString().length() && maxWidth > font.width("...")) {
                rendered = font.plainSubstrByWidth(line.getString(), maxWidth - font.width("...")) + "...";
            }
            Component toDraw = Component.literal(rendered).withStyle(line.getStyle());
            graphics.drawString(font, toDraw, left, top, 0xFFFFFF);
            top += TinkerStationPanelLayout.DEFAULT_LINE_HEIGHT;
        }
    }

    private static void refreshActiveControls() {
        AbstractContainerScreen<?> screen = activeScreen.get();
        if (screen == null || focusButton == null) return;
        recomputeLayout(screen);
    }

    private static void recomputeLayout(AbstractContainerScreen<?> screen) {
        lastScreenWidth = screen.width;
        lastScreenHeight = screen.height;

        TinkerStationPanelLayout.Rect containerBounds = new TinkerStationPanelLayout.Rect(
                screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
        List<TinkerStationPanelLayout.Rect> obstacles = new ArrayList<>();

        // Include Mantle MultiModuleScreen side panels (adjacent chests, Tinker's Anvil tabs, info panels, add-ons).
        for (Rect2i area : inspectModuleAreas(screen)) {
            if (area == null || area.getWidth() <= 0 || area.getHeight() <= 0) continue;
            TinkerStationPanelLayout.Rect modRect = new TinkerStationPanelLayout.Rect(
                    area.getX(), area.getY(), area.getWidth(), area.getHeight());
            containerBounds = containerBounds.union(modRect);
            obstacles.add(modRect);
        }

        // Avoid overlapping any existing visible widget on the screen (except our own button).
        for (GuiEventListener child : screen.children()) {
            if (child == focusButton) continue;
            if (child instanceof AbstractWidget widget && widget.visible) {
                obstacles.add(new TinkerStationPanelLayout.Rect(
                        widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            }
        }

        List<Component> textLines = lines(screen);
        TinkerStationPanelLayout.Layout layout = TinkerStationPanelLayout.compute(
                screen.width, screen.height, containerBounds, obstacles, textLines.size());
        activeLayout = layout;

        if (focusButton != null) {
            TinkerStationPanelLayout.Rect btn = layout.buttonBounds();
            focusButton.setX(btn.x());
            focusButton.setY(btn.y());
            focusButton.setWidth(btn.width());
            focusButton.setHeight(btn.height());
            focusButton.setMessage(buttonLabel());
            focusButton.setTooltip(layout.compact() ? buildTooltip(screen) : null);
        }
    }

    /** Reflectively queries Mantle's {@code MultiModuleScreen#getModuleAreas()} without hard references. */
    @SuppressWarnings("unchecked")
    private static List<Rect2i> inspectModuleAreas(Screen screen) {
        try {
            Method method = screen.getClass().getMethod("getModuleAreas");
            Object result = method.invoke(screen);
            if (result instanceof List<?> list) {
                List<Rect2i> out = new ArrayList<>(list.size());
                for (Object item : list) {
                    if (item instanceof Rect2i rect) out.add(rect);
                }
                return out;
            }
        } catch (NoSuchMethodException ignored) {
            // Not a MultiModuleScreen; standard AbstractContainerScreen bounds suffice.
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Safe degradation if an upstream signature changes.
        }
        return List.of();
    }

    private static Tooltip buildTooltip(AbstractContainerScreen<?> screen) {
        List<Component> entries = lines(screen);
        MutableComponent combined = Component.empty();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) combined.append(Component.literal("\n"));
            combined.append(entries.get(i));
        }
        return Tooltip.create(combined);
    }

    /** The panel's text: the quote first, then where the focus stands. */
    private static List<Component> lines(AbstractContainerScreen<?> screen) {
        Component quote = quoteMenuId == screen.getMenu().containerId && !quotePreview.isEmpty()
                ? Component.translatable("gui.runicskills.tconstruct.quote",
                        quotePreview.getHoverName(),
                        Component.translatable("gui.runicskills.tconstruct.kind."
                                + quoteKind.toLowerCase(Locale.ROOT)))
                : Component.translatable("gui.runicskills.tconstruct.quote.none");
        if (!focused) {
            return List.of(quote.copy().withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.runicskills.tconstruct.focus.none")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
        return List.of(quote.copy().withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.runicskills.tconstruct.focus.held",
                        controller.getX(), controller.getY(), controller.getZ())
                        .withStyle(ChatFormatting.GOLD),
                Component.translatable("gui.runicskills.tconstruct.focus.remaining",
                        secondsLeft(), bonusPercent).withStyle(ChatFormatting.GRAY),
                Component.translatable("gui.runicskills.tconstruct.focus.associations",
                        associations, owner).withStyle(ChatFormatting.DARK_GRAY),
                Component.translatable(automationRewards
                        ? "gui.runicskills.tconstruct.focus.automation_on"
                        : "gui.runicskills.tconstruct.focus.automation_off")
                        .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static int secondsLeft() {
        Minecraft client = Minecraft.getInstance();
        long now = client.level == null ? statusReceivedAt : client.level.getGameTime();
        long elapsed = Math.max(0L, now - statusReceivedAt);
        return (int) Math.max(0L, (remainingTicks - elapsed) / 20L);
    }

    private static Component buttonLabel() {
        return Component.translatable(focused
                ? "gui.runicskills.tconstruct.release"
                : "gui.runicskills.tconstruct.focus");
    }

    private static void onFocusPressed(AbstractContainerScreen<?> screen) {
        int containerId = screen.getMenu().containerId;
        if (focused && menuKind == WorkshopStatusCP.MENU_CASTING) {
            WorkshopFocusSP.send(containerId, WorkshopFocusSP.Action.ASSOCIATE, menuBlock, token);
            return;
        }
        if (focused) {
            WorkshopFocusSP.send(containerId, WorkshopFocusSP.Action.RELEASE, BlockPos.ZERO, token);
            return;
        }
        WorkshopFocusSP.send(containerId, WorkshopFocusSP.Action.FOCUS, menuBlock, token);
    }

    private static boolean isNativeScreen(Screen screen) {
        return STATION_SCREENS.contains(screen.getClass().getSimpleName());
    }
}
