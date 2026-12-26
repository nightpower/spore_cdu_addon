package com.Harbinger.sporeaddon.industry.reactor;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Bioreactor and flesh engine. */
public final class ReactorContent {
    private ReactorContent() {}

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {}

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) {}
}
