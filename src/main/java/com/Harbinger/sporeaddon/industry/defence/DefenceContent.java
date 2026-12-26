package com.Harbinger.sporeaddon.industry.defence;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Spore filter, sprayer and seismic sensor. */
public final class DefenceContent {
    private DefenceContent() {}

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {}

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) {}
}
