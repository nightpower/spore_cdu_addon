package com.Harbinger.sporeaddon.industry;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** How the infection treats Create's machines, noise and cargo, part of the server config. */
public final class IndustryConfig {
    public static BooleanValue OVERGROWTH, OVERGROWTH_SPREADS, NOISE, CARGO, CARGO_WORMS;
    public static IntValue OVERGROWTH_SPEED, NOISE_THRESHOLD, NOISE_RADIUS, RAID_SIZE, RAID_LIMIT, WORM_CARGO;
    public static DoubleValue OVERGROWTH_STRESS, RAID_CHANCE, RAID_MAX_CHANCE, SPOIL_CHANCE, CARGO_WORM_CHANCE;

    private IndustryConfig() {}

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("create_infection");
        OVERGROWTH = builder.comment("Turning shafts, cogwheels and machines near infected blocks get overgrown with flesh, take more stress and then jam")
                .define("machinesOvergrow", true);
        OVERGROWTH_SPREADS = builder.comment("Heavily overgrown machines infect the machines next to them").define("overgrowthSpreads", true);
        OVERGROWTH_SPEED = builder.comment("Percent of flesh a machine can gain every 5 seconds").defineInRange("overgrowthSpeed", 3, 1, 100);
        OVERGROWTH_STRESS = builder.comment("Stress impact an almost jammed machine gains, multiplied by its speed").defineInRange("overgrowthStress", 8.0, 0, 1024);

        NOISE = builder.comment("Infected hear working factories").define("noiseAttractsInfected", true);
        NOISE_THRESHOLD = builder.comment("Noise that infected start to come from. A machine at 64 rpm makes 1, at 256 rpm 4, a shaft a tenth of that")
                .defineInRange("noiseThreshold", 30, 1, 100000);
        NOISE_RADIUS = builder.comment("How far idle infected hear it, in blocks").defineInRange("noiseRadius", 64, 8, 128);
        RAID_CHANCE = builder.comment("Chance every 10 seconds that a new group comes, at twice the threshold. Doubled at night, grows with noise")
                .defineInRange("raidChance", 0.015, 0, 1);
        RAID_MAX_CHANCE = builder.defineInRange("raidMaxChance", 0.08, 0, 1);
        RAID_SIZE = builder.comment("Most infected in such a group").defineInRange("raidSize", 4, 1, 32);
        RAID_LIMIT = builder.comment("No new group comes while this many Spore mobs are around").defineInRange("raidLimit", 10, 1, 1000);

        CARGO = builder.comment("Biomass in chests, barrels and item vaults spoils the food next to it, unless a protective block touches the storage")
                .define("cargoSpoils", true);
        SPOIL_CHANCE = builder.comment("Chance every 20 seconds with a stack of 64 inside").defineInRange("spoilChance", 0.5, 0, 1);
        CARGO_WORMS = builder.define("wormsHatchInCargo", true);
        WORM_CARGO = builder.comment("Contaminated items in one storage from which a worm may hatch").defineInRange("wormCargo", 128, 16, 100000);
        CARGO_WORM_CHANCE = builder.comment("Chance every 20 seconds").defineInRange("cargoWormChance", 0.01, 0, 1);
        builder.pop();
    }
}
