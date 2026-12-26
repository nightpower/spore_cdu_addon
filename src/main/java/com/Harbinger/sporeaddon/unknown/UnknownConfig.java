package com.Harbinger.sporeaddon.unknown;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of what rises from victims that Spore has no infected form for, part of the server config. */
public final class UnknownConfig {
    public static DoubleValue MUTATE_CHANCE, CHUNK_CHANCE, CROWD_CHANCE, CROWD_BONUS, CROWD_MAX_CHANCE, CROWD_RADIUS, WORM_CHANCE, VANILLA_WORM_CHANCE, WORM_REACH;
    public static IntValue CROWD_SIZE, MUTANT_LIMIT, CHUNK_GROWTH_SECONDS, CHUNK_SPACING, WORM_COOLDOWN;

    private UnknownConfig() {}

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("unknown_creature");
        MUTATE_CHANCE = builder.comment("Chance that a mob of another mod that Spore cannot convert rises again after a Spore mob killed it")
                .defineInRange("mutateChance", 1.0, 0, 1);
        CHUNK_CHANCE = builder.comment("Chance that it becomes a chunk of flesh that grows into a nest, instead of an unknown creature")
                .defineInRange("fleshChunkChance", 0.01, 0, 1);
        CROWD_SIZE = builder.comment("From this many Spore mobs around the victim the chance is higher").defineInRange("crowdSize", 6, 1, 1000);
        CROWD_RADIUS = builder.defineInRange("crowdRadius", 12.0, 1, 64);
        CROWD_CHANCE = builder.comment("The chance with a crowd of exactly this size").defineInRange("crowdFleshChunkChance", 0.05, 0, 1);
        CROWD_BONUS = builder.comment("Added for every further Spore mob").defineInRange("crowdBonusPerMob", 0.02, 0, 1);
        CROWD_MAX_CHANCE = builder.defineInRange("crowdMaxChance", 0.2, 0, 1);
        CHUNK_GROWTH_SECONDS = builder.comment("How long a chunk of flesh grows until it becomes a nest").defineInRange("fleshChunkGrowthSeconds", 300, 1, 72000);
        CHUNK_SPACING = builder.comment("No chunk of flesh appears this close to a nest or to another chunk").defineInRange("fleshChunkSpacing", 32, 0, 128);
        MUTANT_LIMIT = builder.comment("Unknown creatures and worms within 48 blocks, with more of them victims stay dead").defineInRange("creatureLimit", 12, 0, 1000);
        WORM_CHANCE = builder.comment("Chance that a worm crawls out of the victim instead of an unknown creature")
                .defineInRange("wormChance", 0.35, 0, 1);
        VANILLA_WORM_CHANCE = builder.comment("Chance that a worm crawls out of a vanilla mob that Spore cannot convert. Otherwise it stays dead")
                .defineInRange("vanillaWormChance", 0.35, 0, 1);
        WORM_REACH = builder.comment("Length of the worm's tentacle in blocks").defineInRange("wormReach", 7.0, 2, 16);
        WORM_COOLDOWN = builder.comment("Ticks between two strikes, the strike itself not counted").defineInRange("wormCooldownTicks", 25, 0, 1200);
        builder.pop();
    }
}
