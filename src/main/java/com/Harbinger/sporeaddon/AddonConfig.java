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
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private AddonConfig() {}
}
