package com.Harbinger.sporeaddon.client.mutation;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What each player decides for their own screen. */
public final class MutationClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ABSORB_CAMERA;
    public static final ModConfigSpec.BooleanValue GRAPH_IDLE_MOTION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ABSORB_CAMERA = builder.comment("Switch to third person while you absorb a mob, and back to the first person after that")
                .define("absorbCamera", true);
        GRAPH_IDLE_MOTION = builder.comment("The nodes of the mutation tree keep drifting a little when nobody touches them")
                .define("graphIdleMotion", true);
        SPEC = builder.build();
    }

    private MutationClientConfig() {}
}
