package com.Harbinger.sporeaddon.antigen;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of the antigen, part of the server config. */
public final class AntigenConfig {
    public static IntValue RADIUS, SPLASH_RADIUS, SPRAY_FACTOR;

    private AntigenConfig() {}

    static void define(ModConfigSpec.Builder builder) {
        builder.push("antigen");
        RADIUS = builder.comment("How far the antigen cleans when it is used on a block").defineInRange("antigenRadius", 6, 1, 16);
        SPLASH_RADIUS = builder.comment("How far a splash or lingering potion of purification cleans").defineInRange("antigenSplashRadius", 4, 0, 16);
        SPRAY_FACTOR = builder.comment("How many times more blocks than antiseptic a sprayer cleans with antigen solution").defineInRange("antigenSprayFactor", 4, 1, 64);
        builder.pop();
    }
}
