package com.Harbinger.sporeaddon.industry.living;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Numbers of the living machines, part of the server config. */
public final class LivingConfig {
    public static ModConfigSpec.BooleanValue GROWTH;
    public static ModConfigSpec.IntValue SPINE_MAX_LENGTH, TENDON_MAX_LENGTH, TENDON_REACH, TENDON_TICKS, TENDON_BATCH;
    public static ModConfigSpec.DoubleValue SPINE_GROW_CHANCE, TENDON_GROW_CHANCE, REPAIR_CHANCE;

    private LivingConfig() {}

    static void define(ModConfigSpec.Builder builder) {
        builder.push("create_living");
        GROWTH = builder.comment("Whether spine shafts and tendons grow and repair themselves. The speed also follows the randomTickSpeed game rule")
                .define("growth", true);
        REPAIR_CHANCE = builder.comment("Chance per random tick that the piece next to a gap closes it").defineInRange("repairChance", 1.0, 0, 1);
        SPINE_GROW_CHANCE = builder.comment("Chance per random tick that a free end of a spine shaft grows by one block")
                .defineInRange("spineGrowChance", 0.25, 0, 1);
        SPINE_MAX_LENGTH = builder.comment("A spine shaft of this length stops growing. Closing a gap is always allowed")
                .defineInRange("spineMaxLength", 16, 1, 256);
        TENDON_GROW_CHANCE = builder.comment("Chance per random tick that the free end of a tendon grows toward an inventory")
                .defineInRange("tendonGrowChance", 0.5, 0, 1);
        TENDON_MAX_LENGTH = builder.comment("A row of tendons of this length stops growing. Closing a gap is always allowed")
                .defineInRange("tendonMaxLength", 16, 1, 256);
        TENDON_REACH = builder.comment("How many blocks away a tendon smells an inventory").defineInRange("tendonReach", 5, 1, 12);
        TENDON_TICKS = builder.comment("Ticks an item spends in one tendon").defineInRange("tendonTicksPerBlock", 12, 1, 1200);
        TENDON_BATCH = builder.comment("Items one tendon carries at once").defineInRange("tendonBatch", 8, 1, 64);
        builder.pop();
    }
}
