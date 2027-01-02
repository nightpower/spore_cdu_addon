package com.Harbinger.sporeaddon.mutation.skill;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** The "mutations.skills" section of the server config: everything that is used with a key. Times are in ticks. */
public final class SkillConfig {
    public static DoubleValue HARPOON_RANGE, HARPOON_RANGE_PER_LEVEL, HARPOON_SPEED, HARPOON_LIGHT, HARPOON_DAMAGE, HARPOON_EXHAUSTION;
    public static IntValue HARPOON_COOLDOWN;

    public static DoubleValue COCOON_ABSORB, COCOON_ABSORB_PER_LEVEL, COCOON_BASE_DAMAGE, COCOON_RETURN, COCOON_MAX_DAMAGE, COCOON_RADIUS;
    public static IntValue COCOON_TIME, COCOON_COOLDOWN, COCOON_SHED_SECONDS;

    public static DoubleValue HEARTBEAT_RADIUS, HEARTBEAT_RADIUS_PER_LEVEL, HEARTBEAT_DANGER_RADIUS, HEARTBEAT_EXHAUSTION;
    public static IntValue HEARTBEAT_TIME, HEARTBEAT_TIME_PER_LEVEL, HEARTBEAT_COOLDOWN;

    public static DoubleValue SLAM_LENGTH, SLAM_LENGTH_PER_LEVEL, SLAM_SHARE, SLAM_SHARE_PER_LEVEL, SLAM_LIFT, SLAM_EXHAUSTION;
    public static IntValue SLAM_COOLDOWN;

    public static DoubleValue MEMORY_DAMAGE;
    public static IntValue MEMORY_COOLDOWN;

    public static DoubleValue OFFSPRING_COST, OFFSPRING_RETURN, OFFSPRING_HEALTH, OFFSPRING_HEALTH_PER_LEVEL, OFFSPRING_DAMAGE, OFFSPRING_DAMAGE_PER_LEVEL;
    public static IntValue OFFSPRING_TIME, OFFSPRING_COOLDOWN;

    public static DoubleValue MANDARA_RADIUS, MANDARA_RADIUS_PER_LEVEL, MANDARA_SPREAD, MANDARA_SATIETY;
    public static IntValue MANDARA_OPENING, MANDARA_TIME, MANDARA_TIME_PER_LEVEL, MANDARA_MOBS, MANDARA_MOBS_PER_LEVEL, MANDARA_PAUSE, MANDARA_COOLDOWN;

    public static DoubleValue ORE_RANGE, ORE_RANGE_FACTOR, ORE_EXHAUSTION;
    public static IntValue ORE_SIDE, ORE_WAVE_RANGE, ORE_WAVE_RANGE_PER_LEVEL, ORE_WAVE_REACH, ORE_TIME, ORE_TIME_PER_LEVEL, ORE_COOLDOWN;

    private SkillConfig() {}

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("skills");

        builder.push("harpoon");
        HARPOON_RANGE = builder.comment("Reach at level 1 in blocks").defineInRange("range", 16.0, 2, 64);
        HARPOON_RANGE_PER_LEVEL = builder.defineInRange("rangePerLevel", 6.0, 0, 32);
        HARPOON_SPEED = builder.comment("Blocks per tick the player is pulled with").defineInRange("speed", 1.2, 0.1, 3);
        HARPOON_LIGHT = builder.comment("Mobs up to this width times height are pulled to the player, larger ones pull the player. A zombie is 1.2, an iron golem 3.8")
                .defineInRange("lightMob", 1.7, 0, 100);
        HARPOON_DAMAGE = builder.defineInRange("damage", 2.0, 0, 1000);
        HARPOON_EXHAUSTION = builder.comment("4 exhaustion is one point of food or saturation").defineInRange("exhaustion", 2.0, 0, 40);
        HARPOON_COOLDOWN = builder.defineInRange("cooldown", 30, 0, 72000);
        builder.pop();

        builder.push("cocoon");
        COCOON_TIME = builder.comment("Longest time inside").defineInRange("maxTime", 100, 1, 12000);
        COCOON_ABSORB = builder.comment("Share of the damage the shell takes at level 1").defineInRange("absorb", 0.8, 0, 1);
        COCOON_ABSORB_PER_LEVEL = builder.defineInRange("absorbPerLevel", 0.07, 0, 1);
        COCOON_BASE_DAMAGE = builder.comment("Damage of the flying scutes before the collected damage is added").defineInRange("baseDamage", 4.0, 0, 1000);
        COCOON_RETURN = builder.comment("Share of the collected damage that is added").defineInRange("returned", 0.75, 0, 10);
        COCOON_MAX_DAMAGE = builder.comment("Highest damage per level of the cocoon").defineInRange("maxDamagePerLevel", 20.0, 0, 1000);
        COCOON_RADIUS = builder.comment("Reach of the scutes in blocks, one more with each further level").defineInRange("radius", 5.0, 0, 32);
        COCOON_SHED_SECONDS = builder.comment("How long the chitin is gone after the scutes have flown off, 0 to keep it").defineInRange("chitinGoneSeconds", 30, 0, 36000);
        COCOON_COOLDOWN = builder.defineInRange("cooldown", 300, 0, 72000);
        builder.pop();

        builder.push("heartbeat");
        HEARTBEAT_RADIUS = builder.comment("Reach of the wave at level 1. The client only knows mobs the server sends it, about 48 to 80 blocks")
                .defineInRange("radius", 24.0, 1, 128);
        HEARTBEAT_RADIUS_PER_LEVEL = builder.defineInRange("radiusPerLevel", 8.0, 0, 64);
        HEARTBEAT_TIME = builder.comment("How long mobs stay visible at level 1").defineInRange("time", 120, 1, 12000);
        HEARTBEAT_TIME_PER_LEVEL = builder.defineInRange("timePerLevel", 40, 0, 12000);
        HEARTBEAT_DANGER_RADIUS = builder.comment("Enemies closer than this make the heart beat faster").defineInRange("dangerRadius", 16.0, 0, 64);
        HEARTBEAT_EXHAUSTION = builder.defineInRange("exhaustion", 4.0, 0, 40);
        HEARTBEAT_COOLDOWN = builder.defineInRange("cooldown", 300, 0, 72000);
        builder.pop();

        builder.push("groundSlam");
        SLAM_LENGTH = builder.comment("Length of the row of spikes at level 1 in blocks").defineInRange("length", 8.0, 1, 64);
        SLAM_LENGTH_PER_LEVEL = builder.defineInRange("lengthPerLevel", 3.0, 0, 32);
        SLAM_SHARE = builder.comment("Part of the cleaver's damage a spike does at level 1").defineInRange("damageShare", 0.6, 0, 10);
        SLAM_SHARE_PER_LEVEL = builder.defineInRange("damageSharePerLevel", 0.2, 0, 10);
        SLAM_LIFT = builder.comment("How hard enemies are thrown up").defineInRange("lift", 0.75, 0, 4);
        SLAM_EXHAUSTION = builder.defineInRange("exhaustion", 8.0, 0, 40);
        SLAM_COOLDOWN = builder.defineInRange("cooldown", 160, 0, 72000);
        builder.pop();

        builder.push("fleshMemory");
        MEMORY_DAMAGE = builder.comment("Damage of bones, fire and acid").defineInRange("damage", 6.0, 0, 1000);
        MEMORY_COOLDOWN = builder.defineInRange("cooldown", 20, 0, 72000);
        builder.pop();

        builder.push("offspring");
        OFFSPRING_COST = builder.comment("Part of the hunger bar one of them takes").defineInRange("hunger", 0.15, 0, 1);
        OFFSPRING_RETURN = builder.comment("Part of the price that comes back when a healthy one is taken in again").defineInRange("returned", 0.5, 0, 1);
        OFFSPRING_TIME = builder.comment("How long they live").defineInRange("lifetime", 1200, 20, 72000);
        OFFSPRING_HEALTH = builder.defineInRange("health", 16.0, 1, 1000);
        OFFSPRING_HEALTH_PER_LEVEL = builder.defineInRange("healthPerLevel", 8.0, 0, 1000);
        OFFSPRING_DAMAGE = builder.defineInRange("damage", 4.0, 0, 1000);
        OFFSPRING_DAMAGE_PER_LEVEL = builder.defineInRange("damagePerLevel", 2.0, 0, 1000);
        OFFSPRING_COOLDOWN = builder.defineInRange("cooldown", 60, 0, 72000);
        builder.pop();

        builder.push("mandara");
        MANDARA_OPENING = builder.comment("How long the key has to be held until the flower is open").defineInRange("opening", 40, 1, 1200);
        MANDARA_RADIUS = builder.comment("Reach of the spores at level 1 in blocks").defineInRange("radius", 6.0, 1, 32);
        MANDARA_RADIUS_PER_LEVEL = builder.defineInRange("radiusPerLevel", 1.0, 0, 16);
        MANDARA_TIME = builder.comment("How long the flower and the mobs live at level 1").defineInRange("time", 1200, 20, 72000);
        MANDARA_TIME_PER_LEVEL = builder.defineInRange("timePerLevel", 1200, 0, 72000);
        MANDARA_MOBS = builder.comment("How many mobs may have a flower at once at level 1").defineInRange("mobs", 4, 1, 100);
        MANDARA_MOBS_PER_LEVEL = builder.defineInRange("mobsPerLevel", 3, 0, 100);
        MANDARA_PAUSE = builder.comment("Time between one mob and the next").defineInRange("pause", 10, 1, 1200);
        MANDARA_SPREAD = builder.comment("Chance that the flower of a killed mob takes over another one near it").defineInRange("spreadChance", 0.5, 0, 1);
        MANDARA_SATIETY = builder.comment("Part of the usual satiety such a mob gives a devourer").defineInRange("satiety", 0.5, 0, 1);
        MANDARA_COOLDOWN = builder.comment("Counted from the moment the flower withers").defineInRange("cooldown", 2400, 0, 72000);
        builder.pop();

        builder.push("oreSense");
        ORE_RANGE = builder.comment("How deep behind a wall ore is felt at level 1 in blocks").defineInRange("range", 5.0, 1, 64);
        ORE_RANGE_FACTOR = builder.comment("Every level multiplies the depth by this").defineInRange("rangeFactor", 2.0, 1, 4);
        ORE_SIDE = builder.comment("Blocks to each side of the touched one at level 1, one more with each further level").defineInRange("side", 3, 0, 16);
        ORE_WAVE_RANGE = builder.comment("How far the impulse runs through infected blocks at level 1").defineInRange("waveRange", 32, 1, 128);
        ORE_WAVE_RANGE_PER_LEVEL = builder.defineInRange("waveRangePerLevel", 16, 0, 64);
        ORE_WAVE_REACH = builder.comment("How far from an infected block ore is still felt").defineInRange("waveReach", 3, 1, 8);
        ORE_TIME = builder.comment("How long ore stays visible at level 1").defineInRange("time", 200, 20, 12000);
        ORE_TIME_PER_LEVEL = builder.defineInRange("timePerLevel", 100, 0, 12000);
        ORE_EXHAUSTION = builder.defineInRange("exhaustion", 2.0, 0, 40);
        ORE_COOLDOWN = builder.defineInRange("cooldown", 80, 0, 72000);
        builder.pop();

        builder.pop();
    }

    /** {@code base} at level 1 and {@code more} for each level after that. */
    public static double grow(DoubleValue base, DoubleValue more, int level) { return base.get() + more.get() * Math.max(0, level - 1); }
}
