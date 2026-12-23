package com.otectus.runicskills.client.integration.tconstruct;

import com.otectus.runicskills.client.integration.tconstruct.TinkerStationPanelLayout.Layout;
import com.otectus.runicskills.client.integration.tconstruct.TinkerStationPanelLayout.Placement;
import com.otectus.runicskills.client.integration.tconstruct.TinkerStationPanelLayout.Rect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TinkerStationPanelLayoutTest {

    @Test
    void standardStationViewportPlacesLeftWithUnifiedBounds() {
        // 1920x1080 at GUI scale 3 -> 640x360
        Rect station = new Rect(232, 97, 176, 166);
        Layout layout = TinkerStationPanelLayout.compute(640, 360, station, List.of(), 5);
        assertEquals(Placement.LEFT, layout.placement());
        assertFalse(layout.compact());
        assertTrue(layout.panelBounds().fitsWithin(640, 360, TinkerStationPanelLayout.DEFAULT_MARGIN));
        assertFalse(layout.panelBounds().intersects(station));
        // Button and text derive from the exact same panel bounds.
        assertEquals(layout.panelBounds().x(), layout.buttonBounds().x());
        assertEquals(layout.panelBounds().y(), layout.buttonBounds().y());
        assertEquals(layout.panelBounds().x(), layout.textX());
        assertTrue(layout.textY() > layout.buttonBounds().bottom());
    }

    @Test
    void avoidsNativeLeftSideChestPanelAndRightInfoPanel() {
        // Station with left adjacent chest module and right Tinkers info panel on 640x360.
        Rect main = new Rect(232, 97, 176, 166);
        Rect leftChest = new Rect(110, 97, 118, 166);
        Rect rightInfo = new Rect(412, 97, 118, 166);
        Rect union = main.union(leftChest).union(rightInfo);

        Layout layout = TinkerStationPanelLayout.compute(640, 360, union, List.of(leftChest, rightInfo), 5);
        assertTrue(layout.panelBounds().fitsWithin(640, 360, TinkerStationPanelLayout.DEFAULT_MARGIN));
        assertFalse(layout.panelBounds().intersects(main));
        assertFalse(layout.panelBounds().intersects(leftChest));
        assertFalse(layout.panelBounds().intersects(rightInfo));
        // Left of leftChest is only 110 - 6 - 104 = 0 < margin(4), so it moves cleanly out of the left side.
        assertNotEquals(Placement.LEFT, layout.placement());
    }

    @Test
    void avoidsJeiAndAddonWidgetsByMovingToAvailableSide() {
        // 480x320 (GUI scale 4 on 1080p-ish) with left side panel AND top bar widget obstacle.
        Rect station = new Rect(152, 80, 176, 166);
        Rect leftAddon = new Rect(40, 80, 110, 166);
        Rect topAddon = new Rect(100, 4, 280, 72);
        Rect jeiRight = new Rect(336, 4, 140, 312);
        Rect union = station.union(leftAddon);

        Layout layout = TinkerStationPanelLayout.compute(480, 320, union,
                List.of(leftAddon, topAddon, jeiRight), 3);
        assertFalse(layout.panelBounds().intersects(station));
        assertFalse(layout.panelBounds().intersects(leftAddon));
        assertFalse(layout.panelBounds().intersects(topAddon));
        assertFalse(layout.panelBounds().intersects(jeiRight));
        assertTrue(layout.panelBounds().fitsWithin(480, 320, TinkerStationPanelLayout.DEFAULT_MARGIN));
    }

    @Test
    void crampedHighGuiScaleFallsBackToReachableCompactCornerButton() {
        // Extreme GUI scale 4 on 1280x720 -> 320x180 viewport with a 176x166 Tinker's Anvil.
        Rect anvil = new Rect(72, 7, 176, 166);
        Layout layout = TinkerStationPanelLayout.compute(320, 180, anvil, List.of(), 5);
        assertEquals(Placement.COMPACT_FALLBACK, layout.placement());
        assertTrue(layout.compact());
        assertTrue(layout.buttonBounds().fitsWithin(320, 180, TinkerStationPanelLayout.DEFAULT_MARGIN));
        assertFalse(layout.buttonBounds().intersects(anvil));
        assertEquals(layout.panelBounds(), layout.buttonBounds());
    }

    @Test
    void resizeRecomputesLayoutCleanlyBetweenCompactAndFull() {
        Rect smallAnvil = new Rect(72, 7, 176, 166);
        Layout compact = TinkerStationPanelLayout.compute(320, 180, smallAnvil, List.of(), 5);
        assertTrue(compact.compact());

        Rect largeAnvil = new Rect(320, 140, 176, 166);
        Layout expanded = TinkerStationPanelLayout.compute(854, 480, largeAnvil, List.of(), 5);
        assertEquals(Placement.LEFT, expanded.placement());
        assertFalse(expanded.compact());
        assertFalse(expanded.panelBounds().intersects(largeAnvil));
    }
}
