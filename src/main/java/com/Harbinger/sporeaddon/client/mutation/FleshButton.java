package com.Harbinger.sporeaddon.client.mutation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button in the colours of the mutation tree. */
final class FleshButton extends Button {
    FleshButton(int x, int y, int width, int height, Component text, OnPress onPress) {
        super(x, y, width, height, text, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = getX(), top = getY(), right = getX() + width, bottom = getY() + height;
        boolean lit = active && isHoveredOrFocused();
        graphics.fill(left, top, right, bottom, 0xFF140B0B);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, !active ? 0xFF4A3230 : lit ? 0xFFFFD9C4 : 0xFFEDA298);
        graphics.fill(left + 2, top + 2, right - 1, bottom - 1, active ? 0xFF61272E : 0xFF2E1919);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, !active ? 0xFF3A2422 : lit ? 0xFFB5523F : 0xFF8F413B);
        renderScrollingString(graphics, Minecraft.getInstance().font, 3, active ? 0xFFFFF1E4 : 0xFF9A7F76);
    }
}
