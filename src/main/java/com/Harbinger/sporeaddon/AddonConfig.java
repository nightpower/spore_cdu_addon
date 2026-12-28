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
    // Loss of control: doppelganger, Super Nest, global evolution
    public static final ModConfigSpec.BooleanValue DOPPELGANGER_ENABLED;
    public static final ModConfigSpec.DoubleValue BIRTH_HEALTH_LOSS;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_HEALTH_MIN;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_HEALTH_MAX;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_DAMAGE_MIN;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_DAMAGE_MAX;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_SPEED;
    public static final ModConfigSpec.IntValue HUNT_SECONDS;
    public static final ModConfigSpec.IntValue ROOT_SECONDS;
    public static final ModConfigSpec.IntValue CATCH_UP_DISTANCE;
    public static final ModConfigSpec.IntValue STUCK_SECONDS;
    public static final ModConfigSpec.BooleanValue DOPPELGANGER_BREAKS_BLOCKS;
    public static final ModConfigSpec.BooleanValue DOPPELGANGER_BREAKS_CONTAINERS;
    public static final ModConfigSpec.DoubleValue DOPPELGANGER_MAX_HARDNESS;
    public static final ModConfigSpec.IntValue BREAK_TICKS_PER_HARDNESS;
    public static final ModConfigSpec.BooleanValue NEST_ENABLED;
    public static final ModConfigSpec.IntValue NEST_LIMIT;
    public static final ModConfigSpec.IntValue NEST_BLOCKS_PER_TICK;
    public static final ModConfigSpec.DoubleValue NEST_MAX_HARDNESS;
    public static final ModConfigSpec.DoubleValue NEST_HEALTH_MIN;
    public static final ModConfigSpec.DoubleValue NEST_HEALTH_MAX;
    public static final ModConfigSpec.DoubleValue NEST_REGENERATION;
    public static final ModConfigSpec.IntValue NEST_GUARDS_MIN;
    public static final ModConfigSpec.IntValue NEST_GUARDS_MAX;
    public static final ModConfigSpec.IntValue NEST_GUARD_AGE;
    public static final ModConfigSpec.DoubleValue NEST_ACTIVATION_RANGE;
    public static final ModConfigSpec.IntValue NEST_ELITE_INTERVAL;
    public static final ModConfigSpec.IntValue NEST_ELITE_LIMIT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> NEST_ELITES;
    public static final ModConfigSpec.IntValue NEST_CALAMITY_INTERVAL;
    public static final ModConfigSpec.IntValue NEST_CALAMITY_LIMIT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> NEST_CALAMITIES;
    public static final ModConfigSpec.IntValue NEST_DNA_REWARD;
    public static final ModConfigSpec.BooleanValue GLOBAL_EVOLUTION_ENABLED;
    public static final ModConfigSpec.BooleanValue GLOBAL_EVOLUTION_HARDCORE_ONLY;
    public static final ModConfigSpec.IntValue FULLY_EVOLVED_LEVELS;
    public static final ModConfigSpec.IntValue GLOBAL_EVOLUTION_MINUTES;
    public static final ModConfigSpec.IntValue GLOBAL_EVOLUTION_MOBS_PER_SECOND;

    static {
        BUILDER.push("world");
        INFECTION_START_DAY = BUILDER.comment("Full in-game days without infection: until they pass no Spore mob can appear, not even in structures.",
                        "Spawn eggs and commands still work. 0 turns the delay off")
                .defineInRange("infectionStartDay", 0, 0, 100000);
        BUILDER.pop();
        com.Harbinger.sporeaddon.mutation.MutationConfig.define(BUILDER);

        com.Harbinger.sporeaddon.protection.ProtectionConfig.define(BUILDER);
        com.Harbinger.sporeaddon.unknown.UnknownConfig.define(BUILDER);
        com.Harbinger.sporeaddon.industry.IndustryConfig.define(BUILDER);
        com.Harbinger.sporeaddon.industry.defence.DefenceContent.defineConfig(BUILDER);
        com.Harbinger.sporeaddon.antigen.AntigenContent.defineConfig(BUILDER);
        com.Harbinger.sporeaddon.disinfection.DisinfectionContent.defineConfig(BUILDER);
        com.Harbinger.sporeaddon.industry.reactor.ReactorContent.defineConfig(BUILDER);
        com.Harbinger.sporeaddon.industry.living.LivingContent.defineConfig(BUILDER);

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
        BUILDER.push("doppelganger");
        DOPPELGANGER_ENABLED = BUILDER.comment("Whether full overload gives birth to the Alpha Doppelganger").define("enabled", true);
        BIRTH_HEALTH_LOSS = BUILDER.comment("Part of maximum health the birth takes from the player. It never kills")
                .defineInRange("birthHealthLoss", 0.4, 0, 1);
        DOPPELGANGER_HEALTH_MIN = BUILDER.comment("Health when the player has no mutations").defineInRange("healthMin", 250.0, 1, 1024);
        DOPPELGANGER_HEALTH_MAX = BUILDER.comment("Health when the player is fully mutated").defineInRange("healthMax", 400.0, 1, 1024);
        DOPPELGANGER_DAMAGE_MIN = BUILDER.comment("Damage per hit without mutations, before the copied weapon")
                .defineInRange("damageMin", 8.0, 0, 1000);
        DOPPELGANGER_DAMAGE_MAX = BUILDER.defineInRange("damageMax", 18.0, 0, 1000);
        DOPPELGANGER_SPEED = BUILDER.comment("Movement speed, a zombie has 0.23").defineInRange("speed", 0.32, 0.05, 1);
        HUNT_SECONDS = BUILDER.comment("Seconds the player has to kill it before it takes root. Stands still while they are offline")
                .defineInRange("huntSeconds", 150, 1, 3600);
        ROOT_SECONDS = BUILDER.comment("Seconds from taking root to the Super Nest. It can still be killed")
                .defineInRange("rootSeconds", 30, 1, 600);
        CATCH_UP_DISTANCE = BUILDER.comment("Farther than this many blocks it appears near the player instead of walking")
                .defineInRange("catchUpDistance", 64, 16, 512);
        STUCK_SECONDS = BUILDER.comment("Seconds without getting closer before it appears next to the player")
                .defineInRange("stuckSeconds", 15, 3, 600);
        DOPPELGANGER_BREAKS_BLOCKS = BUILDER.comment("Needs the mobGriefing game rule as well").define("breakBlocks", true);
        DOPPELGANGER_BREAKS_CONTAINERS = BUILDER.comment("Whether it also breaks chests, machines and other blocks that store data")
                .define("breakBlocksWithData", false);
        DOPPELGANGER_MAX_HARDNESS = BUILDER.comment("Hardest block it breaks. Obsidian has 50, unbreakable blocks are always safe. See also the block tag sporeaddon:control_protected")
                .defineInRange("maxHardness", 25.0, 0, 1000);
        BREAK_TICKS_PER_HARDNESS = BUILDER.comment("Ticks to break a block for each point of hardness, stone has 1.5")
                .defineInRange("breakTicksPerHardness", 12, 0, 1000);
        BUILDER.pop();
        BUILDER.push("super_nest");
        NEST_ENABLED = BUILDER.comment("The nest changes the terrain. Without it the doppelganger disappears when its time is up")
                .define("enabled", true);
        NEST_LIMIT = BUILDER.comment("How many nests may exist at once").defineInRange("limit", 3, 1, 100);
        NEST_BLOCKS_PER_TICK = BUILDER.comment("The nest has 22500 positions, 150 per tick take 7.5 seconds")
                .defineInRange("blocksPerTick", 150, 1, 22500);
        NEST_MAX_HARDNESS = BUILDER.comment("Hardest block the nest replaces. Unbreakable blocks and blocks that store data always stay")
                .defineInRange("maxHardness", 25.0, 0, 1000);
        NEST_HEALTH_MIN = BUILDER.comment("Health of the heart when the player had no mutations")
                .defineInRange("healthMin", 1500.0, 1, 100000);
        NEST_HEALTH_MAX = BUILDER.defineInRange("healthMax", 2500.0, 1, 100000);
        NEST_REGENERATION = BUILDER.comment("Health per second the heart regains for each living ordinary nest")
                .defineInRange("regenerationPerNest", 2.0, 0, 1000);
        NEST_GUARDS_MIN = BUILDER.comment("Ordinary Spore nests (mounds) around the heart").defineInRange("nestsMin", 4, 0, 32);
        NEST_GUARDS_MAX = BUILDER.defineInRange("nestsMax", 6, 0, 32);
        NEST_GUARD_AGE = BUILDER.comment("Age of these nests, 1 to 4. Older ones are bigger and tougher").defineInRange("nestAge", 3, 1, 4);
        NEST_ACTIVATION_RANGE = BUILDER.comment("The heart calls defenders while a player is this close. Rewards need the same distance")
                .defineInRange("activationRange", 64.0, 1, 256);
        NEST_ELITE_INTERVAL = BUILDER.defineInRange("eliteIntervalSeconds", 10, 1, 3600);
        NEST_ELITE_LIMIT = BUILDER.comment("Living elite mobs of one nest at a time").defineInRange("eliteLimit", 12, 0, 200);
        NEST_ELITES = BUILDER.defineListAllowEmpty("eliteMobs",
                java.util.List.of("spore:knight", "spore:slasher", "spore:stalker", "spore:brute", "spore:howler", "spore:wendigo", "spore:inquisitor", "spore:ogre", "spore:berserker"),
                () -> "spore:", value -> value instanceof String);
        NEST_CALAMITY_INTERVAL = BUILDER.defineInRange("calamityIntervalSeconds", 180, 1, 72000);
        NEST_CALAMITY_LIMIT = BUILDER.comment("Living Calamities near one nest at a time, 0 turns them off")
                .defineInRange("calamityLimit", 1, 0, 20);
        NEST_CALAMITIES = BUILDER.defineListAllowEmpty("calamities",
                java.util.List.of("spore:sieger", "spore:howitzer", "spore:stahl", "spore:hindenburg"),
                () -> "spore:", value -> value instanceof String);
        NEST_DNA_REWARD = BUILDER.comment("Pure DNA of every branch for each symbiote near the destroyed heart")
                .defineInRange("dnaReward", 50, 0, 100000);
        BUILDER.pop();
        BUILDER.push("global_evolution");
        GLOBAL_EVOLUTION_ENABLED = BUILDER.comment("A fully mutated player killed by Spore mobs makes all Spore mobs evolve instead of leaving a nest")
                .define("enabled", true);
        GLOBAL_EVOLUTION_HARDCORE_ONLY = BUILDER.define("hardcoreOnly", true);
        FULLY_EVOLVED_LEVELS = BUILDER.comment("Sum of all mutation levels that counts as fully mutated. Health of the doppelganger and the heart also grows up to it")
                .defineInRange("fullyEvolvedLevels", 100, 1, 100000);
        GLOBAL_EVOLUTION_MINUTES = BUILDER.comment("How long mobs keep evolving fast. 0 means forever")
                .defineInRange("minutes", 20, 0, 10000);
        GLOBAL_EVOLUTION_MOBS_PER_SECOND = BUILDER.comment("How many mobs per dimension may take a step in one second")
                .defineInRange("mobsPerSecond", 8, 1, 1000);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private AddonConfig() {}
}
