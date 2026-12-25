package com.Harbinger.sporeaddon.client.hud;

import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Half-transparent overload bar in the lower left corner, only shown to symbiotes. */
public final class OverloadHud {
    private static final int WIDTH = 82;
    private static final int HEIGHT = 5;

    private OverloadHud() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()) return;
        SymbiosisData data = Symbiosis.get(minecraft.player);
        if (!data.symbiote()) return;

        float share = data.overload() / SymbiosisData.MAX_OVERLOAD;
        int x = 6;
        int y = graphics.guiHeight() - 12;
        int color = 0xB0000000 | Mth.hsvToRgb(0.28F * (1 - share), 0.85F, 0.8F);

        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 0x80140A10);
        graphics.fill(x, y, x + Math.round(WIDTH * share), y + HEIGHT, color);
        graphics.drawString(minecraft.font, Component.translatable("hud.sporeaddon.overload", Math.round(data.overload())),
                x, y - 11, 0xB0E8D8D0);
    }
}
