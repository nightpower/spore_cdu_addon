package com.Harbinger.sporeaddon.devourer;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

import java.util.EnumMap;
import java.util.Map;

/** Numbers of the devourer branch, part of the server config. */
public final class DevourerConfig {
    public static DoubleValue FULL_MINUTES, LOW_HUNGER, RISK_4, RISK_8, RISK_ALL;
    public static BooleanValue DRAIN_IN_PEACEFUL;

    public static DoubleValue RANGE, ESCAPE_CHANCE, OVERLOAD, STRONG_PEACEFUL_HEALTH;
    public static IntValue PULL, COOLDOWN;
    public static DoubleValue ABSORPTION_CHANCE, DNA_CHANCE, DNA_BONUS;

    public static DoubleValue DIGESTION_1, DIGESTION_3, DIGESTION_SATIETY, DIGESTION_HEAL;
    public static DoubleValue FURY_DECAY, DIVINE_CAP;
    public static IntValue DIVINE_MINUTES;

    public static DoubleValue BURST_CHARGE, BURST_CHARGE_ELITE, BURST_RADIUS, BURST_RADIUS_PER_LEVEL, BURST_DAMAGE;
    public static IntValue BURST_HOLD, BURST_MOBS, BURST_BUFF_SECONDS, BURST_SHED_SECONDS;

    public static DoubleValue SEED_CHANCE;
    public static IntValue STRAIN_COST;
    public static DoubleValue HOST_HEALTH, HOST_DAMAGE, HOST_MAX_FURY;

    static final Map<Food, DoubleValue> SATIETY = new EnumMap<>(Food.class);
    static final Map<Food, DoubleValue> FURY = new EnumMap<>(Food.class);
    private static final DoubleValue[] THRESHOLD = new DoubleValue[4];
    private static final DoubleValue[] WEAPON = new DoubleValue[3];
    private static final DoubleValue[] ARMOR = new DoubleValue[3];
    private static final DoubleValue[] FURY_CAP = new DoubleValue[3];

    private DevourerConfig() {}

    /** Largest part of its health a hostile mob may have left, for grip levels 0 to 3. */
    public static double threshold(int grip) { return THRESHOLD[Math.clamp(grip, 0, 3)].get(); }

    public static double weaponRepair(int level) { return level <= 0 ? 0 : WEAPON[Math.min(level, 3) - 1].get(); }

    public static double armorRepair(int level) { return level <= 0 ? 0 : ARMOR[Math.min(level, 3) - 1].get(); }

    public static double furyCap(int level) { return level <= 0 ? 0 : FURY_CAP[Math.min(level, 3) - 1].get(); }

    private static void levels(ModConfigSpec.Builder builder, DoubleValue[] into, String name, int first, double max, double... defaults) {
        for (int i = 0; i < into.length; i++) into[i] = builder.defineInRange(name + (first + i), defaults[i], 0, max);
    }

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("devourer");
        FULL_MINUTES = builder.comment("Minutes a full hunger bar lasts at normal speed").defineInRange("fullMinutes", 20.0, 0.1, 10_000);
        LOW_HUNGER = builder.comment("Below this part of the bar the player is warned and the damage bonus stops").defineInRange("lowHunger", 0.25, 0, 1);
        DRAIN_IN_PEACEFUL = builder.define("hungerInPeaceful", false);
        builder.comment("How much faster hunger gets with 4, 8 and all levels of the branch, 1 is twice as fast. In between it grows evenly");
        RISK_4 = builder.defineInRange("hungerSpeedUpAt4", 0.3, 0, 100);
        RISK_8 = builder.defineInRange("hungerSpeedUpAt8", 0.7, 0, 100);
        RISK_ALL = builder.defineInRange("hungerSpeedUpAtAll", 1.0, 0, 100);

        builder.push("grip");
        RANGE = builder.comment("Reach in blocks. Levels 1 and 3 add one more each").defineInRange("range", 5.0, 1, 16);
        PULL = builder.comment("Ticks a mob is dragged before it is eaten").defineInRange("pullTime", 16, 1, 200);
        COOLDOWN = builder.defineInRange("cooldown", 20, 0, 72000);
        levels(builder.comment("Largest part of its health a hostile mob may have left, by grip level"), THRESHOLD, "healthShare", 0, 1, 0.2, 0.3, 0.4, 0.5);
        STRONG_PEACEFUL_HEALTH = builder.comment("Peaceful mobs with more health than this have to be weakened too").defineInRange("strongPeacefulHealth", 40.0, 0, 100_000);
        ESCAPE_CHANCE = builder.comment("Chance that a hostile mob tears itself free below grip level 2").defineInRange("escapeChance", 0.25, 0, 1);
        OVERLOAD = builder.comment("Percent of overload per eaten mob").defineInRange("overloadPerMob", 0.5, 0, 100);
        ABSORPTION_CHANCE = builder.comment("Chance of absorption DNA").defineInRange("absorptionDnaChance", 0.25, 0, 1);
        DNA_CHANCE = builder.comment("Chance of DNA of another branch").defineInRange("dnaChance", 0.35, 0, 1);
        builder.pop();

        builder.push("satiety");
        SATIETY.put(Food.NORMAL, builder.comment("Part of the hunger bar one mob fills").defineInRange("normal", 0.05, 0, 1));
        SATIETY.put(Food.VILLAGER, builder.defineInRange("villager", 0.25, 0, 1));
        SATIETY.put(Food.HOSTILE, builder.defineInRange("hostile", 0.35, 0, 1));
        SATIETY.put(Food.ELITE, builder.defineInRange("elite", 0.6, 0, 1));
        builder.pop();

        builder.push("digestion");
        DIGESTION_1 = builder.comment("Hunger speed from level 1").defineInRange("hungerSpeed1", 0.75, 0, 1);
        DIGESTION_3 = builder.comment("Hunger speed from level 3").defineInRange("hungerSpeed3", 0.5, 0, 1);
        DIGESTION_SATIETY = builder.comment("Extra satiety from level 2").defineInRange("extraSatiety", 0.5, 0, 100);
        DIGESTION_HEAL = builder.comment("Health per mob from level 2").defineInRange("heal", 4.0, 0, 1000);
        DNA_BONUS = builder.comment("DNA chances are multiplied by this from level 3").defineInRange("dnaMultiplier", 1.5, 1, 100);
        builder.pop();

        builder.push("repair");
        levels(builder.comment("Part of the durability one mob repairs"), WEAPON, "weapon", 1, 1, 0.1, 0.2, 0.35);
        levels(builder, ARMOR, "armor", 1, 1, 0.05, 0.1, 0.2);
        builder.pop();

        builder.push("fury");
        FURY.put(Food.NORMAL, builder.comment("Damage bonus of one mob, 0.01 is one percent").defineInRange("normal", 0.01, 0, 100));
        FURY.put(Food.VILLAGER, builder.defineInRange("villager", 0.04, 0, 100));
        FURY.put(Food.HOSTILE, builder.defineInRange("hostile", 0.04, 0, 100));
        FURY.put(Food.ELITE, builder.defineInRange("elite", 0.15, 0, 100));
        levels(builder.comment("Highest bonus by level"), FURY_CAP, "cap", 1, 100, 0.2, 0.4, 0.6);
        FURY_DECAY = builder.comment("Bonus lost per minute").defineInRange("decayPerMinute", 0.05, 0, 100);
        DIVINE_MINUTES = builder.comment("Divine stage: how long every single bonus lasts").defineInRange("divineMinutes", 20, 1, 1440);
        DIVINE_CAP = builder.comment("Divine stage: highest total bonus, 0 for no limit").defineInRange("divineCap", 0.0, 0, 100_000);
        SEED_CHANCE = builder.comment("Chance that a mob of #sporeaddon:hunger_seed_bosses drops a Hunger Seed").defineInRange("seedChance", 1.0, 0, 1);
        STRAIN_COST = builder.comment("Absorption DNA that turns a Hunger Seed into a Devourer Strain").defineInRange("strainCost", 5, 0, 100_000);
        builder.pop();

        builder.push("burst");
        BURST_CHARGE = builder.comment("Part of the burst charge one eaten infected mob gives").defineInRange("charge", 0.1, 0, 1);
        BURST_CHARGE_ELITE = builder.comment("The same for strong ones").defineInRange("chargeElite", 0.25, 0, 1);
        BURST_HOLD = builder.comment("Ticks the key has to be held").defineInRange("holdTime", 50, 1, 1200);
        BURST_RADIUS = builder.comment("Reach at level 1 in blocks").defineInRange("radius", 10.0, 1, 64);
        BURST_RADIUS_PER_LEVEL = builder.comment("Added with each further level").defineInRange("radiusPerLevel", 3.0, 0, 16);
        BURST_MOBS = builder.comment("Mobs dragged in at once, the nearest first").defineInRange("maxMobs", 24, 1, 200);
        BURST_DAMAGE = builder.comment("Damage of the blast. It never kills what the tentacles can eat").defineInRange("damage", 20.0, 0, 10_000);
        BURST_BUFF_SECONDS = builder.comment("How long the effects last. Every level adds one: strength, regeneration, resistance, speed, absorption")
                .defineInRange("buffSeconds", 30, 1, 3600);
        BURST_SHED_SECONDS = builder.comment("The burst blows the player's chitin off for that long, 0 to keep it").defineInRange("chitinGoneSeconds", 120, 0, 36000);
        builder.pop();

        builder.push("host");
        HOST_HEALTH = builder.comment("Health of the mob a starved player turns into, times the player's own maximum").defineInRange("health", 4.0, 0.1, 50);
        HOST_DAMAGE = builder.comment("Its damage without mutated arms, before the weapon").defineInRange("damage", 6.0, 0, 1000);
        HOST_MAX_FURY = builder.comment("Highest damage bonus it takes over from the player").defineInRange("maxFury", 1.0, 0, 100);
        builder.pop();
        builder.pop();
    }
}
