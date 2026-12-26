package com.Harbinger.sporeaddon.industry.reactor;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** Lines for the tooltip of Create's goggles, which leaves room for an icon on the left. */
final class Goggles {
    private Goggles() {}

    static void line(List<Component> tooltip, MutableComponent text, ChatFormatting color) {
        tooltip.add(Component.literal("    ").append(text.withStyle(color)));
    }
}
