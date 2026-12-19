package com.otectus.runicskills.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * Texture-backed overview button opening the Runic Powers catalogue.
 *
 * <p>Preserves the 20x20 footprint, tooltip, narration, click sound, and native 16x16 rune emblem.
 */
public final class PowersIconButton extends Button {
    public static final int SIZE = 20;

    public PowersIconButton(int x, int y, OnPress onPress) {
        super(x, y, SIZE, SIZE, Component.translatable("screen.runicskills.powers.open"),
                onPress, DEFAULT_NARRATION);
        setTooltip(Tooltip.create(Component.translatable("screen.runicskills.powers.open.tooltip")));
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        PowersGuiSprites.Sprite background = !this.active ? PowersGuiSprites.BTN_DISABLED
                : isFocused() ? PowersGuiSprites.BTN_FOCUSED
                : isHovered() ? PowersGuiSprites.BTN_HOVER
                : PowersGuiSprites.BTN_NORMAL;

        RenderSystem.enableBlend();
        try {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            PowersGuiSprites.blitSprite(graphics, PowersGuiSprites.BUTTON_TEXTURE, x, y, background);
            if (!this.active) {
                graphics.setColor(0.55F, 0.55F, 0.55F, 0.70F);
            }
            graphics.blit(PowersGuiSprites.RUNE_ICON, x + 2, y + 2, 0.0F, 0.0F, 16, 16, 16, 16);
        } finally {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }
}
