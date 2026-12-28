package com.Harbinger.sporeaddon.unknown;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of what rises from victims that Spore has no infected form for, part of the server config. */
public final class UnknownConfig {
    public static DoubleValue MUTATE_CHANCE, CHUNK_CHANCE, CROWD_CHANCE, CROWD_BONUS, CROWD_MAX_CHANCE, CROWD_RADIUS, WORM_CHANCE, VANILLA_WORM_CHANCE, WORM_REACH;
    public static IntValue CROWD_SIZE, MUTANT_LIMIT, CHUNK_GROWTH_SECONDS, CHUNK_SPACING, WORM_COOLDOWN, WORM_KILLS, WORM_BURROW_COOLDOWN, BOSS_BROOD, NETHER_BLIGHT_STAGE, NETHER_BLIGHT_SPEED, NETHER_BLIGHT_RADIUS, PORTAL_RANGE;
    public static BooleanValue WORM_EATS_BLOCKS, WORM_BURROWS, WORM_BOSS, WORM_SEEKS_PORTALS;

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
        WORM_KILLS = builder.comment("Kills a worm needs for each stage. It has four stages, after them it becomes the Mother of Worms")
                .defineInRange("wormKillsPerStage", 5, 1, 10000);
        WORM_BOSS = builder.comment("Whether worms may grow into the boss. There is never more than one within 128 blocks").define("wormBecomesBoss", true);
        BOSS_BROOD = builder.comment("The boss brings young worms along until there are this many around it").defineInRange("bossBrood", 4, 0, 50);
        WORM_EATS_BLOCKS = builder.comment("Worms eat blocks in their way, harder ones with every stage. Never chests, machines and what protective blocks cover. Needs the mobGriefing game rule")
                .define("wormEatsBlocks", true);
        WORM_BURROWS = builder.comment("Worms crawl to their prey under the ground").define("wormBurrows", true);
        WORM_BURROW_COOLDOWN = builder.comment("Ticks before a worm can dig in again").defineInRange("wormBurrowCooldownTicks", 200, 0, 72000);
        NETHER_BLIGHT_STAGE = builder.comment("From this stage on a worm in the Nether infects everything around it. The boss is stage 5, 6 turns it off. Needs the mobGriefing game rule")
                .defineInRange("netherBlightStage", 3, 1, 6);
        NETHER_BLIGHT_SPEED = builder.comment("Blocks infected in each tick, for all worms of the Nether together").defineInRange("netherBlightBlocksPerTick", 24, 0, 1000);
        NETHER_BLIGHT_RADIUS = builder.comment("How far from the worm, in blocks").defineInRange("netherBlightRadius", 96, 1, 256);
        WORM_SEEKS_PORTALS = builder.comment("Worms from netherBlightStage on go for a Nether portal when there is neither prey nor a lure. Protective blocks near the portal keep them out")
                .define("wormSeeksPortals", true);
        PORTAL_RANGE = builder.comment("How far they feel a portal, in blocks").defineInRange("wormPortalRange", 64, 1, 128);
        builder.pop();
    }
}
