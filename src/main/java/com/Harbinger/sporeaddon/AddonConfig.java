package com.Harbinger.sporeaddon;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Balance numbers live here (world/serverconfig/sporeaddon-server.toml), not in the code. */
public final class AddonConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue INFECTION_START_DAY;

    public static final ModConfigSpec.IntValue SNOW_BURST_RADIUS;
    public static final ModConfigSpec.DoubleValue CURE_CHANCE;

    public static final ModConfigSpec.IntValue CONTACT_INFECTION_SECONDS;
    public static final ModConfigSpec.BooleanValue KEEP_ON_DEATH;
    public static final ModConfigSpec.DoubleValue AGGRO_RANGE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue AGGRO_NEEDS_SIGHT;
    public static final ModConfigSpec.DoubleValue DAMAGE_BONUS_MIN;
    public static final ModConfigSpec.DoubleValue DAMAGE_BONUS_MAX;
    public static final ModConfigSpec.DoubleValue SPREAD_CHANCE;
    public static final ModConfigSpec.IntValue SPREAD_RADIUS;

    public static final ModConfigSpec.DoubleValue OVERLOAD_PER_HIT;
    public static final ModConfigSpec.DoubleValue OVERLOAD_PER_SECOND;
    public static final ModConfigSpec.DoubleValue DISINFECTOR_POWER;
    public static final ModConfigSpec.IntValue DISINFECTOR_COOLDOWN;

    public static final ModConfigSpec.IntValue EXTRACTOR_ENERGY_PER_TICK;
    public static final ModConfigSpec.IntValue EXTRACTOR_CAPACITY;
    public static final ModConfigSpec.IntValue EXTRACTOR_MAX_RECEIVE;
    public static final ModConfigSpec.IntValue EXTRACTOR_CYCLE_TICKS;
    public static final ModConfigSpec.DoubleValue COMMON_CHANCE;
    public static final ModConfigSpec.DoubleValue RARE_CHANCE;
    public static final ModConfigSpec.IntValue DNA_PER_EXTRACTION;
    public static final ModConfigSpec.IntValue DNA_PER_ITEM;
    public static final ModConfigSpec.DoubleValue EXPLOSION_CHANCE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_POWER;
    public static final ModConfigSpec.BooleanValue EXPLOSION_BREAKS_BLOCKS;
    public static final ModConfigSpec.BooleanValue EXPLOSION_DROPS_MACHINE;
    public static final ModConfigSpec.IntValue SPROUT_GROWTH_TICKS;
    public static final ModConfigSpec.DoubleValue CATALYST_BONUS;
    public static final ModConfigSpec.IntValue CATALYST_LIMIT;
    public static final ModConfigSpec.DoubleValue RESONANCE_BONUS;
    public static final ModConfigSpec.IntValue RESONANCE_LIMIT;
    public static final ModConfigSpec.DoubleValue OPTIMIZER_ENERGY_SAVING;
    public static final ModConfigSpec.DoubleValue OPTIMIZER_TIME_PENALTY;
    public static final ModConfigSpec.IntValue OPTIMIZER_LIMIT;

    static {
        BUILDER.push("world");
        INFECTION_START_DAY = BUILDER.comment("Full in-game days without infection: until they pass no Spore mob can appear, not even in structures.",
                        "Spawn eggs and commands still work. 0 turns the delay off")
                .defineInRange("infectionStartDay", 0, 0, 100000);
        BUILDER.pop();
        com.Harbinger.sporeaddon.mutation.MutationConfig.define(BUILDER);

        BUILDER.push("freezing_round");
        SNOW_BURST_RADIUS = BUILDER.comment("Radius of the snow burst in blocks").defineInRange("burstRadius", 4, 1, 8);
        CURE_CHANCE = BUILDER.comment("Chance that an infected mob turns back into what it was. Otherwise it dies")
                .defineInRange("cureChance", 0.5, 0, 1);
        BUILDER.pop();

        BUILDER.push("symbiosis");
        CONTACT_INFECTION_SECONDS = BUILDER.comment("Seconds of standing in biomass before a player becomes a symbiote. 0 turns it off")
                .defineInRange("contactInfectionSeconds", 120, 0, 3600);
        KEEP_ON_DEATH = BUILDER.comment("Keep symbiosis, DNA and mutations after death. Overload is always reset")
                .define("keepOnDeath", true);
        AGGRO_RANGE_MULTIPLIER = BUILDER.comment("How much farther Spore mobs notice a symbiote")
                .defineInRange("aggroRangeMultiplier", 2.0, 1, 4);
        AGGRO_NEEDS_SIGHT = BUILDER.comment("Whether a mob has to see the symbiote to be drawn from the extra distance")
                .define("aggroNeedsSight", true);
        DAMAGE_BONUS_MIN = BUILDER.comment("Extra damage from Spore mobs with no overload (0.5 = +50%)")
                .defineInRange("damageBonusMin", 0.5, 0, 10);
        DAMAGE_BONUS_MAX = BUILDER.comment("Extra damage from Spore mobs at full overload")
                .defineInRange("damageBonusMax", 1.0, 0, 10);
        SPREAD_CHANCE = BUILDER.comment("Chance that a mob dying near a symbiote spreads infection to the ground")
                .defineInRange("spreadChance", 0.35, 0, 1);
        SPREAD_RADIUS = BUILDER.defineInRange("spreadRadius", 3, 1, 8);
        BUILDER.pop();

        BUILDER.push("overload");
        OVERLOAD_PER_HIT = BUILDER.comment("Percent per hit taken").defineInRange("perHit", 1.0, 0, 100);
        OVERLOAD_PER_SECOND = BUILDER.comment("Percent per second in an infected area").defineInRange("perSecondInInfection", 0.5, 0, 100);
        DISINFECTOR_POWER = BUILDER.comment("Percent of overload the disinfector removes").defineInRange("disinfectorPower", 100.0, 1, 100);
        DISINFECTOR_COOLDOWN = BUILDER.comment("Disinfector cooldown in ticks").defineInRange("disinfectorCooldown", 600, 0, 72000);
        BUILDER.pop();

        BUILDER.push("dna_extractor");
        EXTRACTOR_ENERGY_PER_TICK = BUILDER.comment("FE per tick while working")
                .defineInRange("energyPerTick", 500, 0, 1000000);
        EXTRACTOR_CAPACITY = BUILDER.comment("FE the machine can hold")
                .defineInRange("energyCapacity", 100000, 1, 100000000);
        EXTRACTOR_MAX_RECEIVE = BUILDER.comment("Most FE taken in by one transfer")
                .defineInRange("maxReceive", 5000, 1, 100000000);
        EXTRACTOR_CYCLE_TICKS = BUILDER.comment("Length of one cycle in ticks")
                .defineInRange("cycleTicks", 100, 1, 72000);
        COMMON_CHANCE = BUILDER.comment("Percent chance of DNA from items in #sporeaddon:biomaterial/common")
                .defineInRange("commonChance", 0.003, 0, 100);
        RARE_CHANCE = BUILDER.comment("Percent chance of DNA from items in #sporeaddon:biomaterial/rare")
                .defineInRange("rareChance", 0.3, 0, 100);
        DNA_PER_EXTRACTION = BUILDER.comment("DNA items made by one successful cycle")
                .defineInRange("dnaPerExtraction", 1, 1, 64);
        DNA_PER_ITEM = BUILDER.comment("DNA the player gets from using one DNA item")
                .defineInRange("dnaPerItem", 1, 1, 10000);
        EXPLOSION_CHANCE = BUILDER.comment("Percent chance per cycle that the machine explodes")
                .defineInRange("explosionChance", 30.0, 0, 100);
        EXPLOSION_POWER = BUILDER.comment("Strength of the explosion, TNT is 4")
                .defineInRange("explosionPower", 2.0, 0, 16);
        EXPLOSION_BREAKS_BLOCKS = BUILDER.comment("Whether the explosion breaks the blocks around the machine")
                .define("explosionBreaksBlocks", false);
        EXPLOSION_DROPS_MACHINE = BUILDER.comment("Whether the exploded machine drops as an item. Its contents always drop")
                .define("explosionDropsMachine", true);
        SPROUT_GROWTH_TICKS = BUILDER.comment("Ticks until the fungus left by an explosion becomes a nest")
                .defineInRange("sproutGrowthTicks", 1200, 4, 1000000);
        CATALYST_BONUS = BUILDER.comment("Percent added to the DNA chance by one nether catalyst")
                .defineInRange("catalystBonus", 2.5, 0, 100);
        CATALYST_LIMIT = BUILDER.comment("Most nether catalysts in one machine")
                .defineInRange("catalystLimit", 4, 1, 64);
        RESONANCE_BONUS = BUILDER.comment("Percent added to the DNA chance by one resonance module")
                .defineInRange("resonanceBonus", 10.0, 0, 100);
        RESONANCE_LIMIT = BUILDER.comment("Most resonance modules in one machine")
                .defineInRange("resonanceLimit", 4, 1, 64);
        OPTIMIZER_ENERGY_SAVING = BUILDER.comment("Percent of FE per tick saved by one energy optimizer")
                .defineInRange("optimizerEnergySaving", 40.0, 0, 100);
        OPTIMIZER_TIME_PENALTY = BUILDER.comment("Percent added to the cycle length by one energy optimizer")
                .defineInRange("optimizerTimePenalty", 25.0, 0, 1000);
        OPTIMIZER_LIMIT = BUILDER.comment("Most energy optimizers in one machine")
                .defineInRange("optimizerLimit", 1, 1, 64);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private AddonConfig() {}
}
