package com.Harbinger.sporeaddon.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** The "?" in the windows of machines. Pointing at it explains how the machine is used. */
public final class MachineHelp {
    public static final int SIZE = 11;
    private static final int WIDTH = 230;

    private MachineHelp() {}

    public static void render(GuiGraphics graphics, Font font, String machine, int x, int y, int mouseX, int mouseY, Object... args) {
        boolean hovered = mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE;
        graphics.fill(x, y, x + SIZE, y + SIZE, 0xFF1A0E0E);
        graphics.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, hovered ? 0xFFB4483C : 0xFF7A2E28);
        graphics.drawString(font, "?", x + 3, y + 2, 0xFFF0D8C8, false);
        if (hovered) graphics.renderTooltip(font, lines(font, machine, args), mouseX, mouseY);
    }

    /** The title and then help.sporeaddon.[machine].1, .2 and so on, as many as the language file has. */
    private static List<FormattedCharSequence> lines(Font font, String machine, Object... args) {
        String key = "help.sporeaddon." + machine;
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.translatable(key).withStyle(ChatFormatting.GOLD), WIDTH));
        for (int step = 1; I18n.exists(key + "." + step); step++) {
            lines.addAll(font.split(Component.translatable(key + "." + step, args).withStyle(ChatFormatting.GRAY), WIDTH));
        }
        return lines;
    }
}
