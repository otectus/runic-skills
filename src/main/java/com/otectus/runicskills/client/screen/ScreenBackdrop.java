package com.otectus.runicskills.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The backdrop the 1.20.1 screens drew with {@code renderBackground(GuiGraphics)}: the in-world dimming
 * gradient, then {@link ScreenEvent.BackgroundRendered} for mods that draw on top of it.
 *
 * <p>Since 1.20.2, {@code Screen#render} draws the background itself before the widgets. These screens
 * paint their panels first and call {@code super.render} afterwards for the widgets, so they override
 * {@code renderBackground} to do nothing and call {@link #draw} at the start of {@code render} instead;
 * otherwise the background would be painted over the panels. The gradient is the one
 * {@link Screen#renderTransparentBackground} draws, which is the same colour pair 1.20.1 used.
 */
public final class ScreenBackdrop {
    private ScreenBackdrop() {}

    public static void draw(Screen screen, GuiGraphics graphics) {
        screen.renderTransparentBackground(graphics);
        NeoForge.EVENT_BUS.post(new ScreenEvent.BackgroundRendered(screen, graphics));
    }
}
