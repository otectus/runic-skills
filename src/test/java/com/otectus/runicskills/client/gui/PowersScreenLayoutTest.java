package com.otectus.runicskills.client.gui;

import com.otectus.runicskills.client.gui.PowersScreenLayout.ColumnLayout;
import com.otectus.runicskills.client.gui.PowersScreenLayout.Rect;
import com.otectus.runicskills.client.gui.PowersScreenLayout.RowLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PowersScreenLayoutTest {

    @Test
    void normalAndWideViewportsKeepThreeSideBySideColumns() {
        for (int[] size : new int[][]{{427, 240}, {471, 277}, {640, 360}, {960, 540}}) {
            int w = size[0];
            int h = size[1];
            PowersScreenLayout layout = PowersScreenLayout.compute(w, h, 0);
            assertFalse(layout.compactMode(), "expected wide 3-column layout at " + w + "x" + h);
            assertTrue(layout.compactTabs().isEmpty());
            assertEquals(3, layout.columns().size());

            Rect panel = layout.panelRect();
            assertTrue(panel.x() >= 2 && panel.right() <= w - 2);
            assertTrue(panel.y() >= 2 && panel.bottom() <= h - 2);

            for (int i = 0; i < 3; i++) {
                ColumnLayout col = layout.columns().get(i);
                assertEquals(i, col.tierIndex());
                assertTrue(col.wellRect().x() >= panel.x() + PowersScreenLayout.PANEL_PAD_X);
                assertTrue(col.wellRect().right() <= panel.right() - PowersScreenLayout.PANEL_PAD_X);
                assertTrue(col.scrollTrackRect().x() >= col.rowAreaRect().right());
                assertTrue(col.scrollTrackRect().right() <= col.wellRect().right());

                RowLayout row0 = PowersScreenLayout.rowLayout(col, 0);
                assertTrue(row0.contentRect().width() >= PowersScreenLayout.MIN_COL_NAME_W,
                        "name area clipped below minimum at " + w + "x" + h + ": " + row0.contentRect().width());
                assertEquals(18, row0.slotRect().width());
                assertEquals(18, row0.slotRect().height());
                assertEquals(16, row0.iconRect().width());
                assertEquals(16, row0.iconRect().height());
                assertEquals(16, row0.actionButtonRect().width());
                assertEquals(16, row0.actionButtonRect().height());
                assertTrue(row0.rowRect().contains(row0.iconRect().x(), row0.iconRect().y()));
                assertTrue(row0.rowRect().contains(row0.actionButtonRect().x(), row0.actionButtonRect().y()));
            }
            // Columns must be strictly disjoint horizontally
            assertTrue(layout.columns().get(0).wellRect().right() < layout.columns().get(1).wellRect().x());
            assertTrue(layout.columns().get(1).wellRect().right() < layout.columns().get(2).wellRect().x());
        }
    }

    @Test
    void compactViewportsSwitchToThreeTabsAboveSingleWideList() {
        for (int[] size : new int[][]{{300, 200}, {314, 185}, {320, 240}, {360, 240}}) {
            int w = size[0];
            int h = size[1];
            PowersScreenLayout layout = PowersScreenLayout.compute(w, h, 1);
            assertTrue(layout.compactMode(), "expected compact tabbed mode at " + w + "x" + h);
            assertEquals(3, layout.compactTabs().size());
            assertEquals(1, layout.columns().size());
            assertEquals(1, layout.columns().get(0).tierIndex());

            Rect panel = layout.panelRect();
            assertTrue(panel.y() - PowersScreenLayout.TAB_VISIBLE_H >= 2,
                    "tabs clipped at top edge on " + w + "x" + h);
            assertTrue(panel.bottom() <= h - 2);

            for (int i = 0; i < 3; i++) {
                Rect tab = layout.compactTabs().get(i);
                assertEquals(panel.y() - PowersScreenLayout.TAB_VISIBLE_H, tab.y());
                int expectedH = (i == 1) ? PowersScreenLayout.TAB_SELECTED_H : PowersScreenLayout.TAB_VISIBLE_H;
                assertEquals(expectedH, tab.height());
                if (i > 0) {
                    assertTrue(layout.compactTabs().get(i - 1).right() < tab.x(), "tabs must not overlap");
                }
            }

            RowLayout row0 = PowersScreenLayout.rowLayout(layout.columns().get(0), 0);
            assertTrue(row0.contentRect().width() >= 180,
                    "compact single list should give wide name room, got " + row0.contentRect().width());
        }
    }

    @Test
    void scrollClampingThumbBoundsAndDragConversionAreConsistent() {
        PowersScreenLayout layout = PowersScreenLayout.compute(640, 360, 0);
        ColumnLayout col = layout.columns().get(0);
        int visible = layout.rowsVisible();
        assertEquals(0, PowersScreenLayout.clampScroll(5, 0, visible));
        assertEquals(0, PowersScreenLayout.clampScroll(-3, 49, visible));
        int max = PowersScreenLayout.maxScroll(49, visible);
        assertEquals(max, PowersScreenLayout.clampScroll(999, 49, visible));

        Rect track = col.scrollTrackRect();
        Rect topThumb = PowersScreenLayout.scrollThumbRect(track, 0, 49, visible);
        Rect bottomThumb = PowersScreenLayout.scrollThumbRect(track, max, 49, visible);
        assertEquals(track.y() + 1, topThumb.y());
        assertEquals(track.bottom() - 1, bottomThumb.bottom());

        assertEquals(0, PowersScreenLayout.scrollOffsetFromMouseY(track, topThumb.height(), topThumb.y(), max));
        assertEquals(max, PowersScreenLayout.scrollOffsetFromMouseY(track, bottomThumb.height(), bottomThumb.bottom(), max));
    }

    @Test
    void focusResolutionPreservesPowerAcrossRefreshOrFallsBackCleanly() {
        List<List<String>> visible = List.of(
                List.of("runicskills:broken_guard", "runicskills:first_heat"),
                List.of("runicskills:clean_exit"),
                List.of()
        );
        assertEquals("runicskills:first_heat",
                PowersScreenLayout.resolveRestoredPowerId("runicskills:first_heat", 0, 1, visible, false));
        assertEquals("runicskills:first_heat",
                PowersScreenLayout.resolveRestoredPowerId("runicskills:removed_power", 0, 1, visible, true));
        assertNull(PowersScreenLayout.resolveRestoredPowerId("runicskills:removed_power", 0, 1, visible, false));
        assertNull(PowersScreenLayout.resolveRestoredPowerId("runicskills:removed_crown", 2, 0, visible, true));
    }
}
