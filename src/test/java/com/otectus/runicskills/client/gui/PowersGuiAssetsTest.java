package com.otectus.runicskills.client.gui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PowersGuiAssetsTest {
    private static final Path ROOT = Path.of(System.getProperty("user.dir"));
    private static final Path GUI_TEX = ROOT.resolve("src/main/resources/assets/runicskills/textures/gui");

    @Test
    void textureSheetsExistWithExpectedDimensionsAndAlpha() throws IOException {
        BufferedImage rune = ImageIO.read(GUI_TEX.resolve("powers.png").toFile());
        assertNotNull(rune);
        assertEquals(16, rune.getWidth());
        assertEquals(16, rune.getHeight());

        BufferedImage button = ImageIO.read(GUI_TEX.resolve("powers_button.png").toFile());
        assertNotNull(button);
        assertEquals(128, button.getWidth());
        assertEquals(32, button.getHeight());
        assertTrue(button.getColorModel().hasAlpha());

        for (int u : new int[]{0, 20, 40, 60}) {
            assertHasOpaquePixels(button, u, 0, 20, 20, "button@" + u);
        }

        BufferedImage menu = ImageIO.read(GUI_TEX.resolve("powers_menu.png").toFile());
        assertNotNull(menu);
        assertEquals(256, menu.getWidth());
        assertEquals(256, menu.getHeight());
        assertTrue(menu.getColorModel().hasAlpha());

        // Panel outer rounded corners must be transparent like vanilla containers
        assertEquals(0, menu.getRGB(0, 0) >>> 24);
        assertEquals(0, menu.getRGB(47, 0) >>> 24);
        assertEquals(0, menu.getRGB(0, 47) >>> 24);
        assertEquals(0, menu.getRGB(47, 47) >>> 24);

        // Pulse overlay must stay hollow inside (1..16, 1..16) so the power emblem shows clearly
        assertHasOpaquePixels(menu, 204, 0, 18, 18, "pulse_overlay");
        for (int py = 2; py < 16; py++) {
            for (int px = 2; px < 16; px++) {
                assertEquals(0, menu.getRGB(204 + px, py) >>> 24,
                        "pulse_overlay center must remain transparent at " + px + "," + py);
            }
        }

        // Verify all documented sprite regions contain opaque artwork
        assertHasOpaquePixels(menu, 0, 0, 48, 48, "panel_frame");
        assertHasOpaquePixels(menu, 56, 0, 48, 48, "well_frame");
        assertHasOpaquePixels(menu, 0, 56, 32, 20, "tab_unselected");
        assertHasOpaquePixels(menu, 0, 80, 32, 23, "tab_selected");
        assertHasOpaquePixels(menu, 0, 112, 64, 22, "row_normal");
        assertHasOpaquePixels(menu, 0, 184, 64, 22, "row_equipped");
        assertHasOpaquePixels(menu, 0, 208, 64, 22, "row_disabled");
        assertHasOpaquePixels(menu, 144, 0, 18, 18, "emblem_slot");
        assertHasOpaquePixels(menu, 144, 48, 16, 16, "action_btn_normal");
        assertHasOpaquePixels(menu, 144, 68, 10, 10, "glyph_plus");
        assertHasOpaquePixels(menu, 168, 68, 10, 10, "glyph_minus");
        assertHasOpaquePixels(menu, 144, 84, 9, 9, "marker_equipped");
        assertHasOpaquePixels(menu, 156, 84, 9, 9, "marker_warning");
        assertHasOpaquePixels(menu, 168, 84, 9, 9, "marker_locked");
        assertHasOpaquePixels(menu, 180, 84, 9, 9, "marker_disabled");
        assertHasOpaquePixels(menu, 144, 112, 8, 24, "scroll_track");
        assertHasOpaquePixels(menu, 156, 112, 6, 15, "scroll_thumb");
    }

    @Test
    void redesignedUiDoesNotDrawFillOrGradientChrome() throws IOException {
        for (String rel : new String[]{
                "src/main/java/com/otectus/runicskills/client/gui/PowersIconButton.java",
                "src/main/java/com/otectus/runicskills/client/screen/PowersScreen.java"
        }) {
            String stripped = stripComments(Files.readString(ROOT.resolve(rel)));
            assertFalse(stripped.contains(".fill("), rel + " must use textures instead of GuiGraphics.fill");
            assertFalse(stripped.contains(".fillGradient("), rel + " must use textures instead of GuiGraphics.fillGradient");
        }
    }

    private static void assertHasOpaquePixels(BufferedImage img, int x, int y, int w, int h, String label) {
        int opaque = 0;
        for (int py = y; py < y + h; py++) {
            for (int px = x; px < x + w; px++) {
                if ((img.getRGB(px, py) >>> 24) == 255) opaque++;
            }
        }
        assertTrue(opaque > 0, "sprite region is empty: " + label);
    }

    private static String stripComments(String src) {
        StringBuilder out = new StringBuilder(src.length());
        int i = 0;
        while (i < src.length()) {
            if (src.startsWith("//", i)) {
                int end = src.indexOf('\n', i);
                i = end < 0 ? src.length() : end;
            } else if (src.startsWith("/*", i)) {
                int end = src.indexOf("*/", i + 2);
                i = end < 0 ? src.length() : end + 2;
            } else {
                out.append(src.charAt(i++));
            }
        }
        return out.toString();
    }
}
