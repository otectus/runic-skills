package com.otectus.runicskills.client.integration.tconstruct;

import java.util.List;

/**
 * Pure, side-effect-free layout solver for {@link TinkerStationPanel} (Issue #9).
 *
 * <p>Computes a single immutable {@link Layout} driving the Focus/Release button bounds, text
 * drawing coordinates, and JEI exclusion rectangle so visual rendering and hit testing can never
 * diverge. Respects the viewport, native multi-module side panels (adjacent chests, info panels,
 * Tinker's Anvil tabs), existing screen widgets, and JEI overlays, falling back to a compact
 * reachable corner button with tooltip when full text placement cannot fit at high GUI scales.
 */
public final class TinkerStationPanelLayout {
    public static final int DEFAULT_PANEL_WIDTH = 104;
    public static final int DEFAULT_BUTTON_HEIGHT = 20;
    public static final int DEFAULT_LINE_HEIGHT = 10;
    public static final int DEFAULT_GAP = 6;
    public static final int DEFAULT_MARGIN = 4;
    public static final int COMPACT_BUTTON_WIDTH = 64;
    public static final int COMPACT_BUTTON_HEIGHT = 18;

    private TinkerStationPanelLayout() {}

    public enum Placement {
        LEFT,
        TOP,
        RIGHT,
        BOTTOM,
        COMPACT_FALLBACK
    }

    public record Rect(int x, int y, int width, int height) {
        public int right() { return x + width; }
        public int bottom() { return y + height; }
        public boolean isEmpty() { return width <= 0 || height <= 0; }

        public boolean intersects(Rect other) {
            if (other == null || isEmpty() || other.isEmpty()) return false;
            return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y;
        }

        public boolean fitsWithin(int screenWidth, int screenHeight, int margin) {
            return x >= margin
                    && y >= margin
                    && right() <= screenWidth - margin
                    && bottom() <= screenHeight - margin;
        }

        public Rect union(Rect other) {
            if (other == null || other.isEmpty()) return this;
            if (isEmpty()) return other;
            int minX = Math.min(x, other.x);
            int minY = Math.min(y, other.y);
            int maxR = Math.max(right(), other.right());
            int maxB = Math.max(bottom(), other.bottom());
            return new Rect(minX, minY, maxR - minX, maxB - minY);
        }
    }

    public record Layout(
            Placement placement,
            Rect panelBounds,
            Rect buttonBounds,
            int textX,
            int textY,
            int textMaxWidth,
            boolean compact) {}

    public static Layout compute(int screenWidth, int screenHeight,
                                 Rect containerBounds, List<Rect> obstacles,
                                 int textLineCount) {
        return compute(screenWidth, screenHeight, containerBounds, obstacles,
                DEFAULT_PANEL_WIDTH, DEFAULT_BUTTON_HEIGHT, textLineCount,
                DEFAULT_LINE_HEIGHT, DEFAULT_GAP, DEFAULT_MARGIN);
    }

    public static Layout compute(int screenWidth, int screenHeight,
                                 Rect containerBounds, List<Rect> obstacles,
                                 int panelWidth, int buttonHeight,
                                 int textLineCount, int lineHeight,
                                 int gap, int margin) {
        int safeLines = Math.max(1, textLineCount);
        int textGap = 4;
        int fullHeight = buttonHeight + textGap + safeLines * lineHeight;
        List<Rect> blockers = obstacles == null ? List.of() : obstacles;

        // 1. Preferred: Left of container/modules.
        int leftX = containerBounds.x() - gap - panelWidth;
        int leftY = clamp(containerBounds.y() + 4, margin, Math.max(margin, screenHeight - margin - fullHeight));
        Rect leftRect = new Rect(leftX, leftY, panelWidth, fullHeight);
        if (isClear(leftRect, screenWidth, screenHeight, margin, containerBounds, blockers)) {
            return fullLayout(Placement.LEFT, leftRect, buttonHeight, textGap);
        }

        // 2. Above container/modules (compact horizontal strip: button on left, text beside or below).
        int topBandWidth = Math.min(Math.max(panelWidth, containerBounds.width()), Math.max(panelWidth, screenWidth - 2 * margin));
        int topX = clamp(containerBounds.x(), margin, Math.max(margin, screenWidth - margin - topBandWidth));
        int topY = containerBounds.y() - gap - fullHeight;
        Rect topRect = new Rect(topX, topY, topBandWidth, fullHeight);
        if (isClear(topRect, screenWidth, screenHeight, margin, containerBounds, blockers)) {
            return fullLayout(Placement.TOP, topRect, buttonHeight, textGap);
        }

        // 3. Right of container/modules (stays clear of Tinkers' right-side InfoPanelScreen & JEI).
        int rightX = containerBounds.right() + gap;
        int rightY = clamp(containerBounds.y() + 4, margin, Math.max(margin, screenHeight - margin - fullHeight));
        Rect rightRect = new Rect(rightX, rightY, panelWidth, fullHeight);
        if (isClear(rightRect, screenWidth, screenHeight, margin, containerBounds, blockers)) {
            return fullLayout(Placement.RIGHT, rightRect, buttonHeight, textGap);
        }

        // 4. Below container/modules.
        int bottomX = clamp(containerBounds.x(), margin, Math.max(margin, screenWidth - margin - topBandWidth));
        int bottomY = containerBounds.bottom() + gap;
        Rect bottomRect = new Rect(bottomX, bottomY, topBandWidth, fullHeight);
        if (isClear(bottomRect, screenWidth, screenHeight, margin, containerBounds, blockers)) {
            return fullLayout(Placement.BOTTOM, bottomRect, buttonHeight, textGap);
        }

        // 5. Compact reachable fallback: button-only with full details in tooltip/narration.
        int compactW = Math.min(COMPACT_BUTTON_WIDTH, Math.max(36, screenWidth - 2 * margin));
        int compactH = COMPACT_BUTTON_HEIGHT;
        int maxX = Math.max(margin, screenWidth - margin - compactW);
        int maxY = Math.max(margin, screenHeight - margin - compactH);
        Rect[] corners = new Rect[] {
                new Rect(margin, margin, compactW, compactH),
                new Rect(maxX, margin, compactW, compactH),
                new Rect(margin, maxY, compactW, compactH),
                new Rect(maxX, maxY, compactW, compactH),
                new Rect(clamp(containerBounds.x(), margin, maxX), margin, compactW, compactH),
                new Rect(clamp(containerBounds.x(), margin, maxX), maxY, compactW, compactH)
        };
        for (Rect candidate : corners) {
            if (isClear(candidate, screenWidth, screenHeight, margin, containerBounds, blockers)) {
                return new Layout(Placement.COMPACT_FALLBACK, candidate, candidate,
                        candidate.x(), candidate.bottom() + 2, candidate.width(), true);
            }
        }
        // Extreme cramped viewport: pick corner with smallest overlap area, always clamped inside viewport.
        Rect best = corners[0];
        long bestOverlap = Long.MAX_VALUE;
        for (Rect candidate : corners) {
            long overlap = overlapArea(candidate, containerBounds);
            for (Rect b : blockers) overlap += overlapArea(candidate, b);
            if (overlap < bestOverlap) {
                bestOverlap = overlap;
                best = candidate;
            }
        }
        return new Layout(Placement.COMPACT_FALLBACK, best, best,
                best.x(), best.bottom() + 2, best.width(), true);
    }

    private static Layout fullLayout(Placement placement, Rect panel, int buttonHeight, int textGap) {
        int btnWidth = Math.min(DEFAULT_PANEL_WIDTH, panel.width());
        Rect button = new Rect(panel.x(), panel.y(), btnWidth, buttonHeight);
        return new Layout(placement, panel, button, panel.x(), panel.y() + buttonHeight + textGap, panel.width(), false);
    }

    private static boolean isClear(Rect candidate, int screenWidth, int screenHeight, int margin,
                                   Rect containerBounds, List<Rect> blockers) {
        if (!candidate.fitsWithin(screenWidth, screenHeight, margin)) return false;
        if (candidate.intersects(containerBounds)) return false;
        for (Rect blocker : blockers) {
            if (candidate.intersects(blocker)) return false;
        }
        return true;
    }

    private static long overlapArea(Rect a, Rect b) {
        if (!a.intersects(b)) return 0L;
        int w = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x());
        int h = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y());
        return (long) Math.max(0, w) * (long) Math.max(0, h);
    }

    private static int clamp(int value, int min, int max) {
        if (max < min) return min;
        return Math.max(min, Math.min(max, value));
    }
}
