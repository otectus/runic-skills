package com.otectus.runicskills.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure-integer layout model for {@code PowersScreen}.
 *
 * <p>Kept independent of Minecraft/NeoForge classes so layout invariants, clipping bounds, scroll
 * limits, and compact-tab switching can be unit-tested directly without booting a client.
 */
public final class PowersScreenLayout {

    public static final int ROW_HEIGHT = 22;
    public static final int SLOT_SIZE = 18;
    public static final int ICON_SIZE = 16;
    public static final int ACTION_BTN_SIZE = 16;
    public static final int SCHOOL_ACCENT_W = 4;
    public static final int SCHOOL_ACCENT_H = 16;
    public static final int MARKER_SIZE = 9;
    public static final int SCROLLBAR_W = 8;
    public static final int MIN_THUMB_H = 15;

    public static final int MAX_PANEL_W = 560;
    public static final int MAX_PANEL_H = 346;
    public static final int PANEL_PAD_X = 8;
    public static final int COL_GAP = 5;
    public static final int MIN_COL_NAME_W = 64;
    // Row chrome inside each column: well border (2) + scroll gap (1) + scrollbar (8) +
    // row left-pad (3) + school accent (4) + gap (1) + slot (18) + text gap (2) +
    // button gap (2) + action btn (16) + row right-pad (3) = 60px.
    public static final int COLUMN_FIXED_CHROME_W = 60;
    public static final int MIN_COL_W = MIN_COL_NAME_W + COLUMN_FIXED_CHROME_W; // 124px

    public static final int TAB_VISIBLE_H = 20;
    public static final int TAB_SELECTED_H = 23;
    public static final int TAB_OVERLAP = 3;
    public static final int TAB_GAP = 2;

    public static final int WIDE_HEADER_H = 32;
    public static final int COMPACT_HEADER_H = 20;
    public static final int FOOTER_H = 26;

    public record Rect(int x, int y, int width, int height) {
        public int right() {
            return x + width;
        }

        public int bottom() {
            return y + height;
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
    }

    public record ColumnLayout(int tierIndex, Rect columnArea, Rect headerRect,
                               Rect wellRect, Rect rowAreaRect, Rect scrollTrackRect) {}

    public record RowLayout(Rect rowRect, Rect schoolAccentRect, Rect slotRect,
                            Rect iconRect, Rect contentRect, Rect actionButtonRect) {}

    private final boolean compactMode;
    private final int rowsVisible;
    private final Rect panelRect;
    private final List<Rect> compactTabs;
    private final List<ColumnLayout> columns;
    private final int footerDividerY;
    private final Rect footerInnerRect;

    private PowersScreenLayout(boolean compactMode, int rowsVisible, Rect panelRect,
                               List<Rect> compactTabs, List<ColumnLayout> columns,
                               int footerDividerY, Rect footerInnerRect) {
        this.compactMode = compactMode;
        this.rowsVisible = rowsVisible;
        this.panelRect = panelRect;
        this.compactTabs = List.copyOf(compactTabs);
        this.columns = List.copyOf(columns);
        this.footerDividerY = footerDividerY;
        this.footerInnerRect = footerInnerRect;
    }

    public boolean compactMode() {
        return compactMode;
    }

    public int rowsVisible() {
        return rowsVisible;
    }

    public Rect panelRect() {
        return panelRect;
    }

    public List<Rect> compactTabs() {
        return compactTabs;
    }

    public List<ColumnLayout> columns() {
        return columns;
    }

    public int footerDividerY() {
        return footerDividerY;
    }

    public Rect footerInnerRect() {
        return footerInnerRect;
    }

    public static PowersScreenLayout compute(int screenWidth, int screenHeight, int activeCompactTierIndex) {
        int clampedTier = Math.max(0, Math.min(2, activeCompactTierIndex));
        int marginX = screenWidth <= 360 ? 6 : (screenWidth <= 460 ? 8 : 14);
        int marginY = screenHeight <= 260 ? 6 : 14;
        int panelW = Math.max(200, Math.min(MAX_PANEL_W, screenWidth - 2 * marginX));
        panelW = Math.min(panelW, Math.max(160, screenWidth - 4));

        int innerW = panelW - 2 * PANEL_PAD_X;
        int colW3 = (innerW - 2 * COL_GAP) / 3;
        boolean compact = colW3 < MIN_COL_W;

        int tabProtrusion = compact ? TAB_VISIBLE_H : 0;
        int headerH = compact ? COMPACT_HEADER_H : WIDE_HEADER_H;
        int minPanelH = headerH + ROW_HEIGHT + 2 + FOOTER_H;
        int maxPanelH = Math.max(minPanelH, Math.min(MAX_PANEL_H, screenHeight - 2 * marginY - tabProtrusion));
        int rowsVisible = Math.max(1, (maxPanelH - headerH - FOOTER_H - 2) / ROW_HEIGHT);
        int wellH = rowsVisible * ROW_HEIGHT + 2;
        int panelH = headerH + wellH + FOOTER_H;

        int panelX = Math.max(2, (screenWidth - panelW) / 2);
        int totalVisualH = tabProtrusion + panelH;
        int blockTop = Math.max(2, (screenHeight - totalVisualH) / 2);
        int panelY = blockTop + tabProtrusion;
        Rect panelRect = new Rect(panelX, panelY, panelW, panelH);

        int wellY = panelY + headerH;
        List<Rect> tabs = new ArrayList<>();
        List<ColumnLayout> cols = new ArrayList<>();

        if (compact) {
            int tabsSpan = panelW - 8;
            int tabBaseW = (tabsSpan - 2 * TAB_GAP) / 3;
            int tabRem = (tabsSpan - 2 * TAB_GAP) % 3;
            int tx = panelX + 4;
            for (int i = 0; i < 3; i++) {
                int tw = tabBaseW + (i < tabRem ? 1 : 0);
                int th = (i == clampedTier) ? TAB_SELECTED_H : TAB_VISIBLE_H;
                tabs.add(new Rect(tx, panelY - TAB_VISIBLE_H, tw, th));
                tx += tw + TAB_GAP;
            }
            cols.add(buildColumn(clampedTier, panelX + PANEL_PAD_X, panelY + 7, innerW, wellY, wellH, 0));
        } else {
            int colsTotalW = innerW - 2 * COL_GAP;
            int baseColW = colsTotalW / 3;
            int rem = colsTotalW % 3;
            int cx = panelX + PANEL_PAD_X;
            for (int i = 0; i < 3; i++) {
                int cw = baseColW + (i < rem ? 1 : 0);
                cols.add(buildColumn(i, cx, panelY + 19, cw, wellY, wellH, 11));
                cx += cw + COL_GAP;
            }
        }

        int wellBottom = wellY + wellH;
        int footerDividerY = wellBottom + 3;
        int footerY = footerDividerY + 3;
        Rect footerInnerRect = new Rect(panelX + PANEL_PAD_X, footerY, innerW, 16);

        return new PowersScreenLayout(compact, rowsVisible, panelRect, tabs, cols, footerDividerY, footerInnerRect);
    }

    private static ColumnLayout buildColumn(int tierIndex, int colX, int headerY, int colW,
                                            int wellY, int wellH, int headerHeight) {
        int headerTop = headerHeight > 0 ? headerY : wellY;
        Rect columnArea = new Rect(colX, headerTop, colW, wellY + wellH - headerTop);
        Rect headerRect = new Rect(colX + 1, headerY, Math.max(0, colW - 2), headerHeight);
        Rect wellRect = new Rect(colX, wellY, colW, wellH);
        int rowAreaW = Math.max(0, colW - 2 - SCROLLBAR_W - 1);
        Rect rowAreaRect = new Rect(colX + 1, wellY + 1, rowAreaW, wellH - 2);
        Rect scrollTrackRect = new Rect(wellRect.right() - 1 - SCROLLBAR_W, wellY + 1, SCROLLBAR_W, wellH - 2);
        return new ColumnLayout(tierIndex, columnArea, headerRect, wellRect, rowAreaRect, scrollTrackRect);
    }

    public static RowLayout rowLayout(ColumnLayout column, int visibleIndex) {
        Rect area = column.rowAreaRect();
        int ry = area.y() + visibleIndex * ROW_HEIGHT;
        Rect rowRect = new Rect(area.x(), ry, area.width(), ROW_HEIGHT);
        Rect schoolAccentRect = new Rect(area.x() + 3, ry + 3, SCHOOL_ACCENT_W, SCHOOL_ACCENT_H);
        Rect slotRect = new Rect(area.x() + 8, ry + 2, SLOT_SIZE, SLOT_SIZE);
        Rect iconRect = new Rect(slotRect.x() + 1, slotRect.y() + 1, ICON_SIZE, ICON_SIZE);
        int actionX = Math.max(slotRect.right() + 2, rowRect.right() - 3 - ACTION_BTN_SIZE);
        Rect actionButtonRect = new Rect(actionX, ry + 3, ACTION_BTN_SIZE, ACTION_BTN_SIZE);
        int contentX = slotRect.right() + 2;
        int contentW = Math.max(0, actionX - 2 - contentX);
        Rect contentRect = new Rect(contentX, ry + 1, contentW, ROW_HEIGHT - 2);
        return new RowLayout(rowRect, schoolAccentRect, slotRect, iconRect, contentRect, actionButtonRect);
    }

    public static int maxScroll(int poolSize, int rowsVisible) {
        return Math.max(0, poolSize - Math.max(1, rowsVisible));
    }

    public static int clampScroll(int scrollOffset, int poolSize, int rowsVisible) {
        return Math.max(0, Math.min(scrollOffset, maxScroll(poolSize, rowsVisible)));
    }

    public static Rect scrollThumbRect(Rect trackRect, int scrollOffset, int poolSize, int rowsVisible) {
        int trackInnerH = Math.max(1, trackRect.height() - 2);
        int thumbW = Math.max(1, trackRect.width() - 2);
        int maxScroll = maxScroll(poolSize, rowsVisible);
        if (maxScroll <= 0 || poolSize <= 0) {
            return new Rect(trackRect.x() + 1, trackRect.y() + 1, thumbW, trackInnerH);
        }
        int thumbH = Math.max(Math.min(MIN_THUMB_H, trackInnerH),
                Math.round((float) trackInnerH * rowsVisible / (float) poolSize));
        thumbH = Math.min(trackInnerH, thumbH);
        int travel = Math.max(0, trackInnerH - thumbH);
        int clamped = clampScroll(scrollOffset, poolSize, rowsVisible);
        int thumbY = trackRect.y() + 1 + (travel == 0 ? 0 : Math.round((float) travel * clamped / (float) maxScroll));
        return new Rect(trackRect.x() + 1, thumbY, thumbW, thumbH);
    }

    public static int scrollOffsetFromMouseY(Rect trackRect, int thumbHeight, double mouseY, int maxScroll) {
        if (maxScroll <= 0) return 0;
        int trackTop = trackRect.y() + 1;
        int trackInnerH = Math.max(1, trackRect.height() - 2);
        int travel = Math.max(0, trackInnerH - thumbHeight);
        if (travel <= 0) return 0;
        double rel = (mouseY - trackTop - thumbHeight / 2.0) / (double) travel;
        return Math.max(0, Math.min(maxScroll, (int) Math.round(rel * maxScroll)));
    }

    public static Rect unavailablePanelRect(int screenWidth, int screenHeight) {
        int panelW = Math.max(180, Math.min(248, screenWidth - 16));
        int panelH = 74;
        return new Rect(Math.max(2, (screenWidth - panelW) / 2),
                Math.max(2, (screenHeight - panelH) / 2), panelW, panelH);
    }

    /**
     * Resolves which visible power id should hold keyboard focus after a refresh/resize/scroll.
     *
     * @return the matching power id if still visible; otherwise a same-tier fallback power id if
     * allowed; otherwise {@code null}.
     */
    public static String resolveRestoredPowerId(String focusedPowerId, int focusedTierIndex, int focusedVisibleRow,
                                                List<List<String>> visibleIdsByTier, boolean allowSameTierFallback) {
        if (focusedPowerId == null) return null;
        for (List<String> tierVisible : visibleIdsByTier) {
            for (String id : tierVisible) {
                if (Objects.equals(focusedPowerId, id)) return id;
            }
        }
        if (!allowSameTierFallback || focusedTierIndex < 0 || focusedTierIndex >= visibleIdsByTier.size()) {
            return null;
        }
        List<String> tierVisible = visibleIdsByTier.get(focusedTierIndex);
        if (tierVisible.isEmpty()) return null;
        int idx = Math.max(0, Math.min(focusedVisibleRow, tierVisible.size() - 1));
        return tierVisible.get(idx);
    }
}
