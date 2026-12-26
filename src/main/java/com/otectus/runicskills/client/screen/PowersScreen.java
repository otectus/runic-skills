package com.otectus.runicskills.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.client.gui.PowerSelectionSnapshot;
import com.otectus.runicskills.client.gui.PowerTuningText;
import com.otectus.runicskills.client.gui.PowersGuiSprites;
import com.otectus.runicskills.client.gui.PowersScreenLayout;
import com.otectus.runicskills.client.gui.PowersScreenLayout.ColumnLayout;
import com.otectus.runicskills.client.gui.PowersScreenLayout.Rect;
import com.otectus.runicskills.client.gui.PowersScreenLayout.RowLayout;
import com.otectus.runicskills.client.tooltip.TooltipWrap;
import com.otectus.runicskills.client.vfx.ProcPulse;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.TConstructPowers;
import com.otectus.runicskills.integration.tide.TidePowers;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.network.packet.common.PowerEquipSP;
import com.otectus.runicskills.registry.ContentGateHooks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.content.ContentStatus;
import com.otectus.runicskills.registry.content.ContentStatusIndex;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerOverrides;
import com.otectus.runicskills.registry.powers.PowerOverridesManager;
import com.otectus.runicskills.registry.powers.PowerSchool;
import com.otectus.runicskills.registry.powers.PowerTier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Powers panel. Displays Marks, Seals, and Crown in a centered vanilla-styled container with
 * three side-by-side recessed list wells on normal viewports and three vanilla top tabs on compact
 * viewports.
 *
 * <p>Opened either via {@code key.runicskills.open_powers} (unbound by default, closes to gameplay)
 * or via the Runic Powers button on {@link RunicSkillsScreen} (returns to Skills on Escape).
 * Equip/unequip mutations round-trip through {@link PowerEquipSP} and refresh when the server's
 * {@code SyncSkillCapabilityCP} updates the local {@link SkillCapability}.
 */
@OnlyIn(Dist.CLIENT)
public class PowersScreen extends Screen {

    private static final int TEXT_TITLE = 0x404040;
    private static final int TEXT_HINT = 0x555555;
    private static final int TEXT_ROW_NORMAL = 0x404040;
    private static final int TEXT_ROW_EQUIPPED = 0x1B4B22;
    private static final int TEXT_ROW_UNAVAILABLE = 0x464646;
    private static final int TEXT_ROW_DISABLED = 0x505050;
    private static final int TEXT_COUNT_EMPTY = 0x5A5A5A;
    private static final int TEXT_COUNT_PARTIAL = 0x1E6B2E;
    private static final int TEXT_COUNT_FULL = 0x8F1D1D;

    private final int[] scroll = new int[]{0, 0, 0};
    private final Screen parent;
    private List<Power> markPool = List.of();
    private List<Power> sealPool = List.of();
    private List<Power> crownPool = List.of();
    private PowerTier activeCompactTier = PowerTier.MARK;
    private PowersScreenLayout layout;
    private PowerSelectionSnapshot displayedSelection;
    private List<String> missingEquipped = List.of();
    private int draggingScrollTier = -1;

    private final List<PowerActionButton> actionButtons = new ArrayList<>();
    private final List<TierTabButton> tabButtons = new ArrayList<>();
    private Button removeMissingButton;
    private FocusTarget pendingInitFocus;
    private int displayedAvailability = -1;
    private List<String> displayedSuspended = List.of();

    public PowersScreen() {
        this(null);
    }

    public PowersScreen(Screen parent) {
        super(Component.translatable("screen.runicskills.powers.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        FocusTarget focus = this.pendingInitFocus != null ? this.pendingInitFocus : captureFocusTarget();
        this.pendingInitFocus = null;
        this.draggingScrollTier = -1;
        rebuildPools();
        refreshLayoutAndWidgets(focus, true);
    }

    @Override
    protected void rebuildWidgets() {
        if (this.pendingInitFocus == null) {
            this.pendingInitFocus = captureFocusTarget();
        }
        super.rebuildWidgets();
    }

    private void rebuildPools() {
        markPool = sortByName(filterHidden(RegistryPowers.getByTier(PowerTier.MARK)));
        sealPool = sortByName(filterHidden(RegistryPowers.getByTier(PowerTier.SEAL)));
        crownPool = sortByName(filterHidden(RegistryPowers.getByTier(PowerTier.CROWN)));
    }

    private static List<Power> filterHidden(List<Power> in) {
        List<Power> out = new ArrayList<>(in);
        SkillCapability cap = SkillCapability.getLocal();
        out.removeIf(power -> RegistryPowers.isHiddenFromUi(power)
                && (cap == null || !cap.isPowerEquipped(power) && !cap.isPowerSuspended(power)));
        out.removeIf(power -> !ContentGateHooks.powerAvailableLocally(power)
                && (cap == null || !cap.isPowerEquipped(power)));
        return out;
    }

    private static List<Power> sortByName(List<Power> in) {
        List<Power> out = new ArrayList<>(in);
        out.sort(Comparator.comparing(power -> Component.translatable(power.getKey()).getString(),
                String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    private List<Power> poolFor(int tierIndex) {
        return switch (tierIndex) {
            case 0 -> markPool;
            case 1 -> sealPool;
            default -> crownPool;
        };
    }

    private static PowerTier tierFor(int tierIndex) {
        return switch (tierIndex) {
            case 0 -> PowerTier.MARK;
            case 1 -> PowerTier.SEAL;
            default -> PowerTier.CROWN;
        };
    }

    private static int usedCount(SkillCapability cap, PowerTier tier) {
        return switch (tier) {
            case MARK -> cap.equippedMarks.size();
            case SEAL -> cap.equippedSeals.size();
            case CROWN -> cap.equippedCrown.isEmpty() ? 0 : 1;
        };
    }

    private void refreshLayoutAndWidgets(FocusTarget focusTarget, boolean allowSameTierFallback) {
        this.layout = PowersScreenLayout.compute(this.width, this.height, this.activeCompactTier.ordinal());
        int rowsVisible = this.layout.rowsVisible();
        for (int i = 0; i < 3; i++) {
            this.scroll[i] = PowersScreenLayout.clampScroll(this.scroll[i], poolFor(i).size(), rowsVisible);
        }

        clearWidgets();
        this.actionButtons.clear();
        this.tabButtons.clear();
        this.removeMissingButton = null;

        SkillCapability cap = SkillCapability.getLocal();
        if (cap == null) {
            this.displayedSelection = null;
            this.missingEquipped = List.of();
            setFocused(null);
            return;
        }

        this.displayedSelection = new PowerSelectionSnapshot(cap.equippedMarks, cap.equippedSeals, cap.equippedCrown,
                HandlerCommonConfig.HANDLER.instance().disabledPowers,
                HandlerCommonConfig.HANDLER.instance().hideDisabledPowers);
        this.displayedAvailability = Availability.clientRevision();
        this.displayedSuspended = List.copyOf(cap.suspendedPowers);
        this.missingEquipped = this.displayedSelection.missingIds(id -> RegistryPowers.getPower(id) != null);

        if (this.layout.compactMode()) {
            List<Rect> tabRects = this.layout.compactTabs();
            for (int i = 0; i < tabRects.size() && i < 3; i++) {
                PowerTier tier = tierFor(i);
                Rect rect = tabRects.get(i);
                boolean selected = tier == this.activeCompactTier;
                int used = usedCount(cap, tier);
                TierTabButton tabBtn = new TierTabButton(rect, tier, selected, used, tier.maxEquipped,
                        b -> selectCompactTier(tier));
                this.tabButtons.add(tabBtn);
                this.addRenderableWidget(tabBtn);
            }
        }

        for (ColumnLayout col : this.layout.columns()) {
            addColumnButtons(cap, poolFor(col.tierIndex()), col);
        }

        if (!this.missingEquipped.isEmpty()) {
            String missingId = this.missingEquipped.get(0);
            Component label = Component.translatable("screen.runicskills.powers.remove_missing",
                    this.missingEquipped.size());
            Rect footer = this.layout.footerInnerRect();
            int maxBtnW = Math.max(72, footer.width() - 32);
            int btnW = Math.min(maxBtnW, Math.max(88, this.font.width(label) + 12));
            this.removeMissingButton = this.addRenderableWidget(Button.builder(label,
                            button -> ServerNetworking.sendToServer(PowerEquipSP.unequipUnknown(missingId)))
                    .bounds(footer.x(), footer.y(), btnW, footer.height())
                    .build());
        }

        restoreFocusTarget(focusTarget, allowSameTierFallback);
    }

    private void addColumnButtons(SkillCapability cap, List<Power> pool, ColumnLayout col) {
        int rowsVisible = this.layout.rowsVisible();
        int start = PowersScreenLayout.clampScroll(this.scroll[col.tierIndex()], pool.size(), rowsVisible);
        for (int i = 0; i < rowsVisible && start + i < pool.size(); i++) {
            Power power = pool.get(start + i);
            RowLayout row = PowersScreenLayout.rowLayout(col, i);
            boolean equipped = cap.isPowerEquipped(power);
            boolean suspended = cap.isPowerSuspended(power);
            boolean disabled = !Availability.of(power).usable();
            boolean unavailable = !equipped && !disabled && !isLocallyEligible(power);
            PowerActionButton btn = new PowerActionButton(
                    row.actionButtonRect(), power, col.tierIndex(), i, equipped, unavailable,
                    b -> {
                        SkillCapability current = SkillCapability.getLocal();
                        if (current != null) {
                            // A suspended Power that cannot come back yet can still be given up.
                            sendEquip(power, !current.isPowerEquipped(power)
                                    && !(current.isPowerSuspended(power) && !Availability.of(power).usable()));
                        }
                    });
            btn.active = !disabled || equipped || suspended;
            this.actionButtons.add(btn);
            this.addRenderableWidget(btn);
        }
    }

    private void selectCompactTier(PowerTier tier) {
        if (this.activeCompactTier == tier) return;
        this.activeCompactTier = tier;
        this.draggingScrollTier = -1;
        refreshLayoutAndWidgets(new TierTabFocus(tier), false);
    }

    private FocusTarget captureFocusTarget() {
        GuiEventListener focused = getFocused();
        if (focused instanceof PowerActionButton btn) {
            return new PowerFocus(btn.power.getFullId(), btn.tierIndex, btn.visibleRow);
        }
        if (focused instanceof TierTabButton tab) {
            return new TierTabFocus(tab.tier);
        }
        if (focused != null && focused == this.removeMissingButton) {
            return RemoveMissingFocus.INSTANCE;
        }
        return null;
    }

    private void restoreFocusTarget(FocusTarget target, boolean allowSameTierFallback) {
        if (target == null) {
            setFocused(null);
            return;
        }
        if (target instanceof PowerFocus pf) {
            List<List<String>> visibleIdsByTier = List.of(
                    visibleIdsForTier(0), visibleIdsForTier(1), visibleIdsForTier(2));
            String resolvedId = PowersScreenLayout.resolveRestoredPowerId(
                    pf.powerId(), pf.tierIndex(), pf.visibleRow(), visibleIdsByTier, allowSameTierFallback);
            if (resolvedId != null) {
                for (PowerActionButton btn : this.actionButtons) {
                    if (Objects.equals(btn.power.getFullId(), resolvedId)) {
                        setFocused(btn);
                        return;
                    }
                }
            }
            setFocused(null);
            return;
        }
        if (target instanceof TierTabFocus tf) {
            for (TierTabButton tab : this.tabButtons) {
                if (tab.tier == tf.tier()) {
                    setFocused(tab);
                    return;
                }
            }
            setFocused(null);
            return;
        }
        if (target == RemoveMissingFocus.INSTANCE && this.removeMissingButton != null) {
            setFocused(this.removeMissingButton);
            return;
        }
        setFocused(null);
    }

    private List<String> visibleIdsForTier(int tierIndex) {
        List<String> ids = new ArrayList<>();
        for (PowerActionButton btn : this.actionButtons) {
            if (btn.tierIndex == tierIndex) {
                ids.add(btn.power.getFullId());
            }
        }
        return ids;
    }

    private void sendEquip(Power power, boolean equip) {
        ServerNetworking.sendToServer(new PowerEquipSP(power, equip));
    }

    private static boolean isLocallyEligible(Power power) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        return PowerEligibility.evaluateEquip(mc.player, power).eligible();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Drawn first by render() through ScreenBackdrop; Screen#render's own call would paint over the panels.
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        ScreenBackdrop.draw(this, g);

        SkillCapability cap = SkillCapability.getLocal();
        if (cap == null) {
            if (this.displayedSelection != null || !children().isEmpty()) {
                clearWidgets();
                this.actionButtons.clear();
                this.tabButtons.clear();
                this.removeMissingButton = null;
                this.displayedSelection = null;
                this.missingEquipped = List.of();
                setFocused(null);
            }
            renderUnavailablePanel(g);
            super.render(g, mouseX, mouseY, partialTicks);
            return;
        }

        if (this.layout == null) {
            this.layout = PowersScreenLayout.compute(this.width, this.height, this.activeCompactTier.ordinal());
        }

        if (this.displayedSelection == null || this.displayedAvailability != Availability.clientRevision()
                || !this.displayedSuspended.equals(cap.suspendedPowers) || !this.displayedSelection.matches(
                cap.equippedMarks, cap.equippedSeals, cap.equippedCrown,
                HandlerCommonConfig.HANDLER.instance().disabledPowers,
                HandlerCommonConfig.HANDLER.instance().hideDisabledPowers)) {
            FocusTarget focus = captureFocusTarget();
            rebuildPools();
            refreshLayoutAndWidgets(focus, true);
        }

        Rect panel = this.layout.panelRect();
        RenderSystem.enableBlend();
        try {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    panel.x(), panel.y(), panel.width(), panel.height(), PowersGuiSprites.PANEL_FRAME);
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }

        // Compact vanilla-ink title inside panel top margin
        int titleX = panel.x() + PowersScreenLayout.PANEL_PAD_X;
        int titleMaxW = Math.max(0, panel.width() - 2 * PowersScreenLayout.PANEL_PAD_X);
        g.enableScissor(titleX, panel.y() + 4, titleX + titleMaxW, panel.y() + 18);
        try {
            g.drawString(this.font, this.title, titleX, panel.y() + 7, TEXT_TITLE, false);
        } finally {
            g.disableScissor();
        }

        Power hoveredPower = null;
        Component overflowHeaderTooltip = null;
        for (ColumnLayout col : this.layout.columns()) {
            PowerTier tier = tierFor(col.tierIndex());
            if (!this.layout.compactMode()) {
                Component clipped = renderColumnHeader(g, cap, tier, col.headerRect(), mouseX, mouseY);
                if (clipped != null) overflowHeaderTooltip = clipped;
            }
            Power colHovered = renderColumn(g, cap, poolFor(col.tierIndex()), col, mouseX, mouseY);
            if (colHovered != null) {
                hoveredPower = colHovered;
            }
        }

        renderFooter(g);

        // Widgets (compact top tabs, row +/- controls, missing recovery button)
        super.render(g, mouseX, mouseY, partialTicks);

        Component hoveredTabTooltip = null;
        for (TierTabButton tab : this.tabButtons) {
            if (tab.isHovered()) {
                hoveredTabTooltip = tab.getMessage();
                break;
            }
        }

        if (hoveredPower != null) {
            renderPowerTooltip(g, hoveredPower, mouseX, mouseY);
        } else if (hoveredTabTooltip != null) {
            g.renderTooltip(this.font, hoveredTabTooltip, mouseX, mouseY);
        } else if (this.removeMissingButton != null && this.removeMissingButton.isHovered()
                && !this.missingEquipped.isEmpty()) {
            g.renderComponentTooltip(this.font,
                    TooltipWrap.wrap(List.of(Component.translatable(
                                    "screen.runicskills.powers.remove_missing.tooltip",
                                    this.missingEquipped.get(0))),
                            Math.max(80, Math.min(280, this.width - 20))),
                    mouseX, mouseY);
        } else if (overflowHeaderTooltip != null) {
            g.renderTooltip(this.font, overflowHeaderTooltip, mouseX, mouseY);
        }
    }

    private void renderUnavailablePanel(GuiGraphics g) {
        Rect box = PowersScreenLayout.unavailablePanelRect(this.width, this.height);
        RenderSystem.enableBlend();
        try {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    box.x(), box.y(), box.width(), box.height(), PowersGuiSprites.PANEL_FRAME);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    box.x() + 8, box.y() + 22, box.width() - 16, box.height() - 30, PowersGuiSprites.EMPTY_PLACARD);
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
        g.drawString(this.font, this.title, box.x() + 8, box.y() + 8, TEXT_TITLE, false);
        Component msg = Component.translatable("screen.runicskills.powers.no_capability");
        g.drawWordWrap(this.font, msg, box.x() + 14, box.y() + 30, Math.max(40, box.width() - 28), TEXT_COUNT_FULL);
    }

    private Component renderColumnHeader(GuiGraphics g, SkillCapability cap, PowerTier tier,
                                           Rect headerRect, int mouseX, int mouseY) {
        int used = usedCount(cap, tier);
        String countText = used + "/" + tier.maxEquipped;
        int countColor = countColor(used, tier.maxEquipped);
        int countW = this.font.width(countText);
        int countX = Math.max(headerRect.x(), headerRect.right() - 2 - countW);
        g.drawString(this.font, countText, countX, headerRect.y() + 1, countColor, false);

        Component tierName = Component.translatable(tier.getKey());
        int nameLeft = headerRect.x() + 2;
        int nameRight = Math.max(nameLeft, countX - 4);
        g.enableScissor(nameLeft, headerRect.y(), nameRight, headerRect.bottom());
        try {
            g.drawString(this.font, tierName, nameLeft, headerRect.y() + 1, TEXT_TITLE, false);
        } finally {
            g.disableScissor();
        }
        if (headerRect.contains(mouseX, mouseY) && this.font.width(tierName) > (nameRight - nameLeft)) {
            return Component.translatable("screen.runicskills.powers.slot_counter", tierName, used, tier.maxEquipped);
        }
        return null;
    }

    private Power renderColumn(GuiGraphics g, SkillCapability cap, List<Power> pool,
                               ColumnLayout col, int mouseX, int mouseY) {
        int tierIdx = col.tierIndex();
        int rowsVisible = this.layout.rowsVisible();
        int scrollOffset = PowersScreenLayout.clampScroll(this.scroll[tierIdx], pool.size(), rowsVisible);
        int maxScroll = PowersScreenLayout.maxScroll(pool.size(), rowsVisible);

        RenderSystem.enableBlend();
        try {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    col.wellRect().x(), col.wellRect().y(), col.wellRect().width(), col.wellRect().height(),
                    PowersGuiSprites.WELL_FRAME);

            Rect track = col.scrollTrackRect();
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    track.x(), track.y(), track.width(), track.height(), PowersGuiSprites.SCROLL_TRACK);

            Rect thumb = PowersScreenLayout.scrollThumbRect(track, scrollOffset, pool.size(), rowsVisible);
            PowersGuiSprites.NineSlice thumbSlice = maxScroll == 0 ? PowersGuiSprites.SCROLL_THUMB_DISABLED
                    : (this.draggingScrollTier == tierIdx || track.contains(mouseX, mouseY))
                    ? PowersGuiSprites.SCROLL_THUMB_HOVER
                    : PowersGuiSprites.SCROLL_THUMB;
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    thumb.x(), thumb.y(), thumb.width(), thumb.height(), thumbSlice);
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }

        Power hovered = null;
        for (int i = 0; i < rowsVisible && scrollOffset + i < pool.size(); i++) {
            Power power = pool.get(scrollOffset + i);
            RowLayout row = PowersScreenLayout.rowLayout(col, i);
            boolean equipped = cap.isPowerEquipped(power);
            boolean disabled = !Availability.of(power).usable();
            boolean unavailable = !equipped && !disabled && !isLocallyEligible(power);
            boolean needsWarning = ContentStatusIndex.effective(power).needsUiLabel();

            PowerActionButton actionBtn = findActionButton(tierIdx, i);
            if (actionBtn != null) {
                actionBtn.unavailable = unavailable;
            }
            boolean rowFocused = actionBtn != null && actionBtn.isFocused();
            boolean rowHovered = col.rowAreaRect().contains(mouseX, mouseY) && row.rowRect().contains(mouseX, mouseY);
            if (rowHovered) {
                hovered = power;
            }

            renderRow(g, power, row, equipped, disabled, unavailable, needsWarning, rowHovered, rowFocused);
        }
        return hovered;
    }

    private void renderRow(GuiGraphics g, Power power, RowLayout row, boolean equipped, boolean disabled,
                           boolean unavailable, boolean needsWarning, boolean rowHovered, boolean rowFocused) {
        PowersGuiSprites.NineSlice plate = equipped
                ? ((rowHovered || rowFocused) ? PowersGuiSprites.ROW_EQUIPPED_HOVER : PowersGuiSprites.ROW_EQUIPPED)
                : (disabled || unavailable)
                ? ((rowHovered || rowFocused) ? PowersGuiSprites.ROW_DISABLED_HOVER : PowersGuiSprites.ROW_DISABLED)
                : rowFocused && !rowHovered
                ? PowersGuiSprites.ROW_FOCUSED
                : rowHovered
                ? PowersGuiSprites.ROW_HOVER
                : PowersGuiSprites.ROW_NORMAL;

        PowersGuiSprites.Sprite slotSprite = (disabled || unavailable) ? PowersGuiSprites.EMBLEM_SLOT_DISABLED
                : equipped ? PowersGuiSprites.EMBLEM_SLOT_EQUIPPED
                : PowersGuiSprites.EMBLEM_SLOT;

        int schoolRgb = schoolColor(power.getSchoolId());
        float sr = ((schoolRgb >> 16) & 0xFF) / 255.0F;
        float sg = ((schoolRgb >> 8) & 0xFF) / 255.0F;
        float sb = (schoolRgb & 0xFF) / 255.0F;
        float schoolDim = (disabled || unavailable) ? 0.62F : 1.0F;

        RenderSystem.enableBlend();
        try {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    row.rowRect().x(), row.rowRect().y(), row.rowRect().width(), row.rowRect().height(), plate);

            // School inlay socket + tinted bar
            PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                    row.schoolAccentRect().x(), row.schoolAccentRect().y(), PowersGuiSprites.SCHOOL_ACCENT_FRAME);
            g.setColor(sr * schoolDim, sg * schoolDim, sb * schoolDim, 1.0F);
            PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                    row.schoolAccentRect().x() + 1, row.schoolAccentRect().y() + 1,
                    PowersGuiSprites.SCHOOL_ACCENT_FILL);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);

            // Recessed 18x18 slot + 16x16 native emblem
            PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                    row.slotRect().x(), row.slotRect().y(), slotSprite);
            if (disabled || unavailable) {
                g.setColor(0.55F, 0.55F, 0.55F, 0.78F);
            }
            g.blit(power.getTexture(), row.iconRect().x(), row.iconRect().y(), 0.0F, 0.0F,
                    PowersScreenLayout.ICON_SIZE, PowersScreenLayout.ICON_SIZE,
                    PowersScreenLayout.ICON_SIZE, PowersScreenLayout.ICON_SIZE);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);

            // Textured activation pulse overlay driven by ProcPulse
            float pulse = ProcPulse.strength(power.getName());
            if (pulse > 0.0F) {
                g.setColor(1.0F, 1.0F, 1.0F, pulse);
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                        row.slotRect().x(), row.slotRect().y(), PowersGuiSprites.PULSE_OVERLAY);
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }

            // Non-color status badges
            int textLeft = row.contentRect().x();
            int textRight = row.contentRect().right();
            int markerY = row.rowRect().y() + 6;
            boolean hasRightMarker = false;
            if (equipped) {
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                        textLeft, markerY, PowersGuiSprites.MARKER_EQUIPPED);
                textLeft += PowersScreenLayout.MARKER_SIZE + 2;
            }
            if (needsWarning) {
                textRight -= PowersScreenLayout.MARKER_SIZE + 1;
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                        textRight + 1, markerY, PowersGuiSprites.MARKER_WARNING);
                hasRightMarker = true;
            }
            if (disabled) {
                textRight -= PowersScreenLayout.MARKER_SIZE + 1;
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                        textRight + 1, markerY, PowersGuiSprites.MARKER_DISABLED);
                hasRightMarker = true;
            } else if (unavailable) {
                textRight -= PowersScreenLayout.MARKER_SIZE + 1;
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE,
                        textRight + 1, markerY, PowersGuiSprites.MARKER_LOCKED);
                hasRightMarker = true;
            }

            int textColor = disabled ? TEXT_ROW_DISABLED
                    : equipped ? TEXT_ROW_EQUIPPED
                    : unavailable ? TEXT_ROW_UNAVAILABLE
                    : TEXT_ROW_NORMAL;
            int clipRight = Math.max(textLeft, hasRightMarker ? textRight - 2 : textRight);
            g.enableScissor(textLeft, row.rowRect().y() + 1, clipRight, row.rowRect().bottom() - 1);
            try {
                g.drawString(this.font, Component.translatable(power.getKey()),
                        textLeft, row.rowRect().y() + 7, textColor, false);
            } finally {
                g.disableScissor();
            }
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    private void renderFooter(GuiGraphics g) {
        Rect panel = this.layout.panelRect();
        Rect footer = this.layout.footerInnerRect();

        RenderSystem.enableBlend();
        try {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                    panel.x() + 6, this.layout.footerDividerY(), panel.width() - 12, 2,
                    PowersGuiSprites.HEADER_RULE);
        } finally {
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }

        int hintX = this.removeMissingButton != null
                ? this.removeMissingButton.getX() + this.removeMissingButton.getWidth() + 6
                : footer.x();
        int hintRight = footer.right();
        if (hintRight > hintX) {
            Component hint = Component.translatable("screen.runicskills.powers.hint");
            g.enableScissor(hintX, footer.y(), hintRight, footer.bottom());
            try {
                g.drawString(this.font, hint, hintX, footer.y() + 4, TEXT_HINT, false);
            } finally {
                g.disableScissor();
            }
        }
    }

    private PowerActionButton findActionButton(int tierIndex, int visibleRow) {
        for (PowerActionButton btn : this.actionButtons) {
            if (btn.tierIndex == tierIndex && btn.visibleRow == visibleRow) {
                return btn;
            }
        }
        return null;
    }

    private static int countColor(int used, int cap) {
        if (used >= cap) return TEXT_COUNT_FULL;
        if (used > 0) return TEXT_COUNT_PARTIAL;
        return TEXT_COUNT_EMPTY;
    }

    private void renderPowerTooltip(GuiGraphics g, Power p, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(p.getKey())
                .copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        lines.add(Component.translatable(p.getTier().getKey())
                .copy().withStyle(ChatFormatting.GOLD));
        ResourceLocation school = p.getSchoolId();
        if (school != null) {
            boolean ownName = RunicSkills.MOD_ID.equals(school.getNamespace())
                    || PowerSchool.isIssSchool(school);
            String langKey = ownName ? "school.runicskills." + school.getPath()
                    : "school." + school.getNamespace() + "." + school.getPath();
            lines.add(Component.translatable(langKey).copy().withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.literal(""));
        PowerOverrides overrides = PowerOverridesManager.forPower(p);
        boolean tuned = overrides != null && (!overrides.values().isEmpty() || overrides.hasIcdTicks());
        if (tuned && !PowerSchool.TINKERING.equals(school) && !PowerSchool.ANGLING.equals(school)) {
            lines.add(Component.translatable("screen.runicskills.powers.tuning.defaults")
                    .withStyle(ChatFormatting.YELLOW));
        }
        lines.add((TidePowers.owns(p)
                ? TidePowers.description(p)
                : TConstructPowers.description(p)).copy().withStyle(ChatFormatting.GRAY));
        if (tuned) {
            lines.add(Component.translatable("screen.runicskills.powers.tuning.title")
                    .withStyle(ChatFormatting.GOLD));
            if (overrides.hasIcdTicks()) {
                addTuningLine(lines, "cooldown_ticks", overrides.icdTicks());
            }
            int shown = 0;
            int limit = Math.min(6, Math.max(1, (this.height - 140) / 12));
            for (Map.Entry<String, Double> entry : overrides.values().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey()).limit(limit).toList()) {
                addTuningLine(lines, entry.getKey(), entry.getValue());
                shown++;
            }
            if (overrides.values().size() > shown) {
                lines.add(Component.translatable("screen.runicskills.powers.tuning.more",
                                overrides.values().size() - shown)
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        int requiredLevel = PowerOverridesManager.requiredSkillLevelOr(p, p.requiredSkillLevel);
        if (requiredLevel > 0 && p.getGoverningSkill() != null) {
            lines.add(Component.literal(""));
            lines.add(Component.translatable("screen.runicskills.powers.requires",
                            Component.translatable(p.getGoverningSkill().getKey()),
                            requiredLevel)
                    .withStyle(ChatFormatting.YELLOW));
        }
        SkillCapability local = SkillCapability.getLocal();
        FeatureAvailability availability = Availability.of(p);
        if (!availability.usable()) {
            lines.add(availability.describe().withStyle(ChatFormatting.RED));
        } else if (availability.isFallback()) {
            lines.add(Component.translatable("tooltip.runicskills.feature.fallback", availability.describe())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (local != null && local.isPowerSuspended(p)) {
            lines.add(Component.translatable(availability.usable() ? "tooltip.runicskills.feature.resume"
                    : "tooltip.runicskills.feature.kept_power").withStyle(ChatFormatting.GRAY));
        }
        if (availability.usable() && Minecraft.getInstance().player != null && local != null && !local.isPowerEquipped(p)) {
            PowerEligibility.Result verdict =
                    PowerEligibility.evaluateEquip(Minecraft.getInstance().player, p);
            if (!verdict.eligible()) {
                lines.add(Component.literal(""));
                lines.add(verdict.describe(p).copy().withStyle(ChatFormatting.RED));
            }
        }
        ContentStatus status = ContentStatusIndex.effective(p);
        if (availability.usable() && status.needsUiLabel()) {
            lines.add(Component.literal(""));
            lines.add(Component.translatable(status.labelKey())
                    .copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
            String explanation = status.labelKey() + ".tooltip";
            lines.add(Component.translatable(explanation).copy().withStyle(ChatFormatting.DARK_GRAY));
        }
        g.renderComponentTooltip(this.font,
                TooltipWrap.wrap(lines, Math.max(80, Math.min(280, this.width - 20))),
                mouseX, mouseY);
    }

    private static void addTuningLine(List<Component> lines, String key, double value) {
        PowerTuningText.Line text = PowerTuningText.format(key, value);
        lines.add(Component.translatable("screen.runicskills.powers.tuning.entry", text.label(),
                        Component.translatable(text.unitKey(), text.number()))
                .withStyle(ChatFormatting.AQUA));
    }

    private static int schoolColor(ResourceLocation school) {
        if (school == null) return 0x8F96A3;
        if (PowerSchool.FIRE.equals(school)) return 0xE25822;
        if (PowerSchool.ICE.equals(school)) return 0x3BA3E0;
        if (PowerSchool.LIGHTNING.equals(school)) return 0xE6C229;
        if (PowerSchool.HOLY.equals(school)) return 0xE6B84C;
        if (PowerSchool.ENDER.equals(school)) return 0x8F4CE6;
        if (PowerSchool.BLOOD.equals(school)) return 0xB82038;
        if (PowerSchool.EVOCATION.equals(school)) return 0x45B845;
        if (PowerSchool.NATURE.equals(school)) return 0x6BB839;
        if (PowerSchool.ELDRITCH.equals(school)) return 0x3AB893;
        if (PowerSchool.TINKERING.equals(school)) return 0xC97A2E;
        if (PowerSchool.ANGLING.equals(school)) return 0x2FA39F;
        if (PowerSchool.PROJECTILE.equals(school)) return 0x6794C8;
        if (PowerSchool.CHANNEL.equals(school)) return 0x5E7FE0;
        if (PowerSchool.SUMMON.equals(school)) return 0x9C65D4;
        if (PowerSchool.MOBILITY.equals(school)) return 0x4EB889;
        if (PowerSchool.WEAPON_CASTER.equals(school)) return 0xCC6045;
        if (PowerSchool.UTILITY.equals(school)) return 0x8A9BB0;
        if (PowerSchool.WEAPON_MASTERY.equals(school)) return 0xB84637;
        if (PowerSchool.AQUAMANCY.equals(school)) return 0x2F7EC9;
        return 0x7A8EA3;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollDelta) {
        if (this.layout == null || SkillCapability.getLocal() == null) return false;
        int colIdx = -1;
        if (this.layout.compactMode()) {
            if (this.layout.panelRect().contains(mouseX, mouseY)) {
                colIdx = this.activeCompactTier.ordinal();
            }
        } else {
            for (ColumnLayout col : this.layout.columns()) {
                if (col.columnArea().contains(mouseX, mouseY)) {
                    colIdx = col.tierIndex();
                    break;
                }
            }
        }
        if (colIdx < 0) return false;
        int dir = scrollDelta > 0 ? -1 : 1;
        int rowsVisible = this.layout.rowsVisible();
        int next = PowersScreenLayout.clampScroll(this.scroll[colIdx] + dir, poolFor(colIdx).size(), rowsVisible);
        if (next == this.scroll[colIdx]) return false;
        FocusTarget focus = captureFocusTarget();
        this.scroll[colIdx] = next;
        refreshLayoutAndWidgets(focus, false);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.layout != null && SkillCapability.getLocal() != null) {
            for (ColumnLayout col : this.layout.columns()) {
                int maxScroll = PowersScreenLayout.maxScroll(poolFor(col.tierIndex()).size(), this.layout.rowsVisible());
                if (maxScroll > 0 && col.scrollTrackRect().contains(mouseX, mouseY)) {
                    this.draggingScrollTier = col.tierIndex();
                    scrollToMouseY(col, mouseY);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && this.draggingScrollTier >= 0 && this.layout != null) {
            for (ColumnLayout col : this.layout.columns()) {
                if (col.tierIndex() == this.draggingScrollTier) {
                    scrollToMouseY(col, mouseY);
                    return true;
                }
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.draggingScrollTier = -1;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void scrollToMouseY(ColumnLayout col, double mouseY) {
        int tierIdx = col.tierIndex();
        List<Power> pool = poolFor(tierIdx);
        int rowsVisible = this.layout.rowsVisible();
        int maxScroll = PowersScreenLayout.maxScroll(pool.size(), rowsVisible);
        Rect thumb = PowersScreenLayout.scrollThumbRect(
                col.scrollTrackRect(), this.scroll[tierIdx], pool.size(), rowsVisible);
        int next = PowersScreenLayout.scrollOffsetFromMouseY(
                col.scrollTrackRect(), thumb.height(), mouseY, maxScroll);
        if (next != this.scroll[tierIdx]) {
            FocusTarget focus = captureFocusTarget();
            this.scroll[tierIdx] = next;
            refreshLayoutAndWidgets(focus, false);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.layout != null && getFocused() instanceof PowerActionButton btn) {
            int tierIdx = btn.tierIndex;
            List<Power> pool = poolFor(tierIdx);
            int rowsVisible = this.layout.rowsVisible();
            int maxScroll = PowersScreenLayout.maxScroll(pool.size(), rowsVisible);
            if (keyCode == GLFW.GLFW_KEY_UP && btn.visibleRow == 0 && this.scroll[tierIdx] > 0) {
                this.scroll[tierIdx]--;
                String targetId = pool.get(this.scroll[tierIdx]).getFullId();
                refreshLayoutAndWidgets(new PowerFocus(targetId, tierIdx, 0), true);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DOWN && btn.visibleRow == rowsVisible - 1
                    && this.scroll[tierIdx] < maxScroll) {
                this.scroll[tierIdx]++;
                int nextIdx = Math.min(pool.size() - 1, this.scroll[tierIdx] + rowsVisible - 1);
                String targetId = pool.get(nextIdx).getFullId();
                refreshLayoutAndWidgets(new PowerFocus(targetId, tierIdx, rowsVisible - 1), true);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private sealed interface FocusTarget permits PowerFocus, TierTabFocus, RemoveMissingFocus {}

    private record PowerFocus(String powerId, int tierIndex, int visibleRow) implements FocusTarget {}

    private record TierTabFocus(PowerTier tier) implements FocusTarget {}

    private enum RemoveMissingFocus implements FocusTarget {INSTANCE}

    private static final class PowerActionButton extends Button {
        private final Power power;
        private final int tierIndex;
        private final int visibleRow;
        private final boolean equipped;
        private boolean unavailable;

        PowerActionButton(Rect rect, Power power, int tierIndex, int visibleRow,
                          boolean equipped, boolean unavailable, OnPress onPress) {
            super(rect.x(), rect.y(), rect.width(), rect.height(),
                    Component.translatable(
                            equipped ? "screen.runicskills.powers.narration.unequip"
                                    : "screen.runicskills.powers.narration.equip",
                            Component.translatable(power.getKey())),
                    onPress, DEFAULT_NARRATION);
            this.power = power;
            this.tierIndex = tierIndex;
            this.visibleRow = visibleRow;
            this.equipped = equipped;
            this.unavailable = unavailable;
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
            PowersGuiSprites.Sprite bg = !this.active ? PowersGuiSprites.ACTION_BTN_DISABLED
                    : isFocused() ? PowersGuiSprites.ACTION_BTN_FOCUSED
                    : isHovered() ? PowersGuiSprites.ACTION_BTN_HOVER
                    : this.unavailable ? PowersGuiSprites.ACTION_BTN_UNAVAILABLE
                    : PowersGuiSprites.ACTION_BTN_NORMAL;

            PowersGuiSprites.Sprite glyph = this.equipped
                    ? (!this.active ? PowersGuiSprites.GLYPH_MINUS_DISABLED : PowersGuiSprites.GLYPH_MINUS)
                    : ((!this.active || this.unavailable)
                    ? PowersGuiSprites.GLYPH_PLUS_DISABLED : PowersGuiSprites.GLYPH_PLUS);

            RenderSystem.enableBlend();
            try {
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE, getX(), getY(), bg);
                PowersGuiSprites.blitSprite(g, PowersGuiSprites.MENU_TEXTURE, getX() + 3, getY() + 3, glyph);
            } finally {
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.disableBlend();
            }
        }
    }

    private static final class TierTabButton extends Button {
        private final PowerTier tier;
        private final boolean selected;
        private final int used;
        private final int cap;

        TierTabButton(Rect rect, PowerTier tier, boolean selected, int used, int cap, OnPress onPress) {
            super(rect.x(), rect.y(), rect.width(), rect.height(),
                    Component.translatable("screen.runicskills.powers.slot_counter",
                            Component.translatable(tier.getKey()), used, cap),
                    onPress, DEFAULT_NARRATION);
            this.tier = tier;
            this.selected = selected;
            this.used = used;
            this.cap = cap;
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
            PowersGuiSprites.NineSlice slice = this.selected
                    ? (isFocused() ? PowersGuiSprites.TAB_SELECTED_FOCUS : PowersGuiSprites.TAB_SELECTED)
                    : isFocused() ? PowersGuiSprites.TAB_UNSELECTED_FOCUS
                    : isHovered() ? PowersGuiSprites.TAB_UNSELECTED_HOVER
                    : PowersGuiSprites.TAB_UNSELECTED;

            RenderSystem.enableBlend();
            try {
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                PowersGuiSprites.blitNineSlice(g, PowersGuiSprites.MENU_TEXTURE,
                        getX(), getY(), getWidth(), getHeight(), slice);
            } finally {
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.disableBlend();
            }

            var font = Minecraft.getInstance().font;
            String countStr = this.used + "/" + this.cap;
            int countW = font.width(countStr);
            int textY = getY() + (this.selected ? 6 : 7);
            int countX = Math.max(getX() + 5, getX() + getWidth() - 5 - countW);
            g.drawString(font, countStr, countX, textY, countColor(this.used, this.cap), false);

            int nameLeft = getX() + 5;
            int nameRight = Math.max(nameLeft, countX - 3);
            g.enableScissor(nameLeft, getY() + 2, nameRight, getY() + 18);
            try {
                g.drawString(font, Component.translatable(this.tier.getKey()),
                        nameLeft, textY, this.selected ? TEXT_TITLE : 0x404040, false);
            } finally {
                g.disableScissor();
            }
        }
    }
}
