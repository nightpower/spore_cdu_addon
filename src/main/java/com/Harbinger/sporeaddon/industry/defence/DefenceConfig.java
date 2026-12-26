package com.Harbinger.sporeaddon.industry.defence;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of the spore filter, the sprayer and the seismic sensor, part of the server config. */
public final class DefenceConfig {
    public static IntValue FILTER_VOLUME, FILTER_OPEN_RADIUS, FILTER_MIN_SPEED, SPRAYER_RANGE, SPRAYER_USE, SPRAYER_BLOCKS, SENSOR_RANGE;
    public static DoubleValue FILTER_STRESS, BILE_DAMAGE, WATER_CHANCE;

    private DefenceConfig() {}

    static void define(ModConfigSpec.Builder builder) {
        builder.push("create_defence");
        FILTER_VOLUME = builder.comment("Largest closed room in blocks that a spore filter keeps clean. A larger one counts as open")
                .defineInRange("filterRoomVolume", 4096, 1, 32768);
        FILTER_OPEN_RADIUS = builder.comment("How far a spore filter works where the room is not closed").defineInRange("filterOpenRadius", 4, 0, 32);
        FILTER_MIN_SPEED = builder.comment("Slowest rotation in RPM at which a spore filter works").defineInRange("filterMinSpeed", 16, 1, 256);
        FILTER_STRESS = builder.comment("Stress impact of a spore filter for every RPM").defineInRange("filterStressImpact", 4.0, 0, 1024);
        SPRAYER_RANGE = builder.comment("Range of the sprayer in blocks").defineInRange("sprayerRange", 8, 1, 16);
        SPRAYER_USE = builder.comment("Fluid in mB that the sprayer uses twice a second").defineInRange("sprayerFluidUse", 10, 1, 1000);
        SPRAYER_BLOCKS = builder.comment("Blocks that antiseptic cleans at most with one such portion").defineInRange("sprayerBlocksPerPortion", 4, 1, 64);
        WATER_CHANCE = builder.comment("Chance that a portion of water has any effect on one infected block").defineInRange("sprayerWaterChance", 0.25, 0, 1);
        BILE_DAMAGE = builder.comment("Damage of one portion of sprayed bile").defineInRange("sprayerBileDamage", 3.0, 0, 1000);
        SENSOR_RANGE = builder.comment("How far a seismic sensor feels a digging worm, in blocks").defineInRange("seismicSensorRange", 32, 1, 128);
        builder.pop();
    }
}
