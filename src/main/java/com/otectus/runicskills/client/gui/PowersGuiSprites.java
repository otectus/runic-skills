package com.otectus.runicskills.client.gui;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Texture-atlas coordinates and integral nine-slice helpers for the Runic Powers UI.
 *
 * <p>All coordinates are expressed in logical atlas pixels so resource packs can replace
 * {@code powers_button.png} or {@code powers_menu.png} at native or scaled resolutions without
 * modifying Java code. See {@code docs/POWERS_UI_SPRITES.md}.
 */
@OnlyIn(Dist.CLIENT)
public final class PowersGuiSprites {

    public static final ResourceLocation BUTTON_TEXTURE =
            new ResourceLocation(RunicSkills.MOD_ID, "textures/gui/powers_button.png");
    public static final ResourceLocation MENU_TEXTURE =
            new ResourceLocation(RunicSkills.MOD_ID, "textures/gui/powers_menu.png");
    public static final ResourceLocation RUNE_ICON =
            new ResourceLocation(RunicSkills.MOD_ID, "textures/gui/powers.png");

    public static final int BUTTON_TEX_W = 128;
    public static final int BUTTON_TEX_H = 32;
    public static final int MENU_TEX_W = 256;
    public static final int MENU_TEX_H = 256;

    // Overview Powers button (128x32)
    public static final Sprite BTN_NORMAL = new Sprite(0, 0, 20, 20, BUTTON_TEX_W, BUTTON_TEX_H);
    public static final Sprite BTN_HOVER = new Sprite(20, 0, 20, 20, BUTTON_TEX_W, BUTTON_TEX_H);
    public static final Sprite BTN_FOCUSED = new Sprite(40, 0, 20, 20, BUTTON_TEX_W, BUTTON_TEX_H);
    public static final Sprite BTN_DISABLED = new Sprite(60, 0, 20, 20, BUTTON_TEX_W, BUTTON_TEX_H);

    // Panel & containers (256x256)
    public static final NineSlice PANEL_FRAME = new NineSlice(0, 0, 48, 48, 5, 5, 5, 5, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice WELL_FRAME = new NineSlice(56, 0, 48, 48, 2, 2, 2, 2, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice HEADER_RULE = new NineSlice(112, 0, 32, 2, 1, 0, 1, 0, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice EMPTY_PLACARD = new NineSlice(112, 8, 32, 16, 3, 3, 3, 3, MENU_TEX_W, MENU_TEX_H);

    // Compact-mode vanilla tabs
    public static final NineSlice TAB_UNSELECTED = new NineSlice(0, 56, 32, 20, 4, 4, 4, 2, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice TAB_UNSELECTED_HOVER = new NineSlice(36, 56, 32, 20, 4, 4, 4, 2, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice TAB_UNSELECTED_FOCUS = new NineSlice(72, 56, 32, 20, 4, 4, 4, 2, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice TAB_SELECTED = new NineSlice(0, 80, 32, 23, 4, 4, 4, 4, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice TAB_SELECTED_FOCUS = new NineSlice(36, 80, 32, 23, 4, 4, 4, 4, MENU_TEX_W, MENU_TEX_H);

    // Power row plates
    public static final NineSlice ROW_NORMAL = new NineSlice(0, 112, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_HOVER = new NineSlice(0, 136, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_FOCUSED = new NineSlice(0, 160, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_EQUIPPED = new NineSlice(0, 184, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_EQUIPPED_HOVER = new NineSlice(68, 184, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_DISABLED = new NineSlice(0, 208, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice ROW_DISABLED_HOVER = new NineSlice(68, 208, 64, 22, 4, 3, 4, 3, MENU_TEX_W, MENU_TEX_H);

    // Recessed emblem slots, pulse overlay, and school inlay
    public static final Sprite EMBLEM_SLOT = new Sprite(144, 0, 18, 18, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite EMBLEM_SLOT_EQUIPPED = new Sprite(164, 0, 18, 18, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite EMBLEM_SLOT_DISABLED = new Sprite(184, 0, 18, 18, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite PULSE_OVERLAY = new Sprite(204, 0, 18, 18, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite SCHOOL_ACCENT_FRAME = new Sprite(144, 24, 4, 16, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite SCHOOL_ACCENT_FILL = new Sprite(152, 24, 2, 14, MENU_TEX_W, MENU_TEX_H);

    // Row action buttons & glyphs
    public static final Sprite ACTION_BTN_NORMAL = new Sprite(144, 48, 16, 16, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite ACTION_BTN_HOVER = new Sprite(162, 48, 16, 16, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite ACTION_BTN_FOCUSED = new Sprite(180, 48, 16, 16, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite ACTION_BTN_DISABLED = new Sprite(198, 48, 16, 16, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite ACTION_BTN_UNAVAILABLE = new Sprite(216, 48, 16, 16, MENU_TEX_W, MENU_TEX_H);

    public static final Sprite GLYPH_PLUS = new Sprite(144, 68, 10, 10, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite GLYPH_PLUS_DISABLED = new Sprite(156, 68, 10, 10, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite GLYPH_MINUS = new Sprite(168, 68, 10, 10, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite GLYPH_MINUS_DISABLED = new Sprite(180, 68, 10, 10, MENU_TEX_W, MENU_TEX_H);

    // Non-color state markers (9x9)
    public static final Sprite MARKER_EQUIPPED = new Sprite(144, 84, 9, 9, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite MARKER_WARNING = new Sprite(156, 84, 9, 9, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite MARKER_LOCKED = new Sprite(168, 84, 9, 9, MENU_TEX_W, MENU_TEX_H);
    public static final Sprite MARKER_DISABLED = new Sprite(180, 84, 9, 9, MENU_TEX_W, MENU_TEX_H);

    // Scrollbar track & thumbs
    public static final NineSlice SCROLL_TRACK = new NineSlice(144, 112, 8, 24, 2, 2, 2, 2, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice SCROLL_THUMB = new NineSlice(156, 112, 6, 15, 2, 3, 2, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice SCROLL_THUMB_HOVER = new NineSlice(166, 112, 6, 15, 2, 3, 2, 3, MENU_TEX_W, MENU_TEX_H);
    public static final NineSlice SCROLL_THUMB_DISABLED = new NineSlice(176, 112, 6, 15, 2, 3, 2, 3, MENU_TEX_W, MENU_TEX_H);

    private PowersGuiSprites() {}

    public record Sprite(int u, int v, int width, int height, int texWidth, int texHeight) {}

    public record NineSlice(int u, int v, int width, int height,
                            int left, int top, int right, int bottom,
                            int texWidth, int texHeight) {}

    /** Draws a fixed-size sprite at integral coordinates using exact atlas dimensions. */
    public static void blitSprite(GuiGraphics graphics, ResourceLocation texture, int x, int y, Sprite sprite) {
        graphics.blit(texture, x, y, (float) sprite.u(), (float) sprite.v(),
                sprite.width(), sprite.height(), sprite.texWidth(), sprite.texHeight());
    }

    /**
     * Draws a nine-sliced region with fixed corners and tiled edges/interior at integral coordinates.
     *
     * <p>Unlike {@code GuiGraphics#blitNineSliced} in 1.20.1, which routes through a 256x256-hardcoded
     * overload, every blit here supplies the explicit atlas size.
     */
    public static void blitNineSlice(GuiGraphics graphics, ResourceLocation texture,
                                     int x, int y, int width, int height, NineSlice slice) {
        if (width <= 0 || height <= 0) return;
        int l = Math.min(slice.left(), width / 2);
        int r = Math.min(slice.right(), width - l);
        int t = Math.min(slice.top(), height / 2);
        int b = Math.min(slice.bottom(), height - t);
        int midDstW = width - l - r;
        int midDstH = height - t - b;
        int srcMidW = Math.max(1, slice.width() - slice.left() - slice.right());
        int srcMidH = Math.max(1, slice.height() - slice.top() - slice.bottom());
        int texW = slice.texWidth();
        int texH = slice.texHeight();

        // Corners
        if (l > 0 && t > 0) {
            graphics.blit(texture, x, y, (float) slice.u(), (float) slice.v(), l, t, texW, texH);
        }
        if (r > 0 && t > 0) {
            graphics.blit(texture, x + width - r, y,
                    (float) (slice.u() + slice.width() - r), (float) slice.v(), r, t, texW, texH);
        }
        if (l > 0 && b > 0) {
            graphics.blit(texture, x, y + height - b,
                    (float) slice.u(), (float) (slice.v() + slice.height() - b), l, b, texW, texH);
        }
        if (r > 0 && b > 0) {
            graphics.blit(texture, x + width - r, y + height - b,
                    (float) (slice.u() + slice.width() - r), (float) (slice.v() + slice.height() - b),
                    r, b, texW, texH);
        }

        // Top & bottom tiled edges
        if (midDstW > 0) {
            if (t > 0) {
                blitTiled(graphics, texture, x + l, y, midDstW, t,
                        slice.u() + slice.left(), slice.v(), srcMidW, t, texW, texH);
            }
            if (b > 0) {
                blitTiled(graphics, texture, x + l, y + height - b, midDstW, b,
                        slice.u() + slice.left(), slice.v() + slice.height() - b, srcMidW, b, texW, texH);
            }
        }

        // Left & right tiled edges
        if (midDstH > 0) {
            if (l > 0) {
                blitTiled(graphics, texture, x, y + t, l, midDstH,
                        slice.u(), slice.v() + slice.top(), l, srcMidH, texW, texH);
            }
            if (r > 0) {
                blitTiled(graphics, texture, x + width - r, y + t, r, midDstH,
                        slice.u() + slice.width() - r, slice.v() + slice.top(), r, srcMidH, texW, texH);
            }
        }

        // Tiled center
        if (midDstW > 0 && midDstH > 0) {
            blitTiled(graphics, texture, x + l, y + t, midDstW, midDstH,
                    slice.u() + slice.left(), slice.v() + slice.top(), srcMidW, srcMidH, texW, texH);
        }
    }

    private static void blitTiled(GuiGraphics graphics, ResourceLocation texture,
                                  int dstX, int dstY, int dstW, int dstH,
                                  int u, int v, int tileW, int tileH,
                                  int texW, int texH) {
        for (int dy = 0; dy < dstH; dy += tileH) {
            int ch = Math.min(tileH, dstH - dy);
            for (int dx = 0; dx < dstW; dx += tileW) {
                int cw = Math.min(tileW, dstW - dx);
                graphics.blit(texture, dstX + dx, dstY + dy, (float) u, (float) v, cw, ch, texW, texH);
            }
        }
    }
}
