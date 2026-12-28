package com.Harbinger.sporeaddon.client.mutation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, !active ? 0xFF4A3230 : lit ? 0xFFE6C9BC : 0xFFB98A7C);
        graphics.fill(left + 2, top + 2, right - 1, bottom - 1, active ? 0xFF5A2A2A : 0xFF2E1919);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, !active ? 0xFF3A2422 : lit ? 0xFF964E42 : 0xFF7E3A34);
        // Vanilla would let a long text scroll, but cuts it in the wrong place when the window is scaled
        Font font = Minecraft.getInstance().font;
        float shrink = Math.min(1, (width - 6F) / font.width(getMessage()));
        graphics.pose().pushPose();
        graphics.pose().translate(left + width / 2F, top + height / 2F, 0);
        graphics.pose().scale(shrink, shrink, 1);
        graphics.drawCenteredString(font, getMessage(), 0, -4, active ? 0xFFFFF1E4 : 0xFF9A7F76);
        graphics.pose().popPose();
    }
}
