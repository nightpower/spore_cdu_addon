package com.Harbinger.sporeaddon.industry.living;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Biomass processing and machines that are alive. */
public final class LivingContent {
    private LivingContent() {}

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {}

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) {}
}
