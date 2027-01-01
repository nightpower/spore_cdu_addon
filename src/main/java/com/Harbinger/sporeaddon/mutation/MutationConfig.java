package com.Harbinger.sporeaddon.mutation;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

import java.util.EnumMap;
import java.util.Map;

/** The "mutations" section of the server config. Times are in ticks. */
public final class MutationConfig {
    public static final Map<Mutation, IntValue> COST = new EnumMap<>(Mutation.class);
    public static final Map<Mutation, DoubleValue> COST_GROWTH = new EnumMap<>(Mutation.class);
    public static final Map<Mutation, IntValue> PARENT_LEVEL = new EnumMap<>(Mutation.class);

    public static DoubleValue OVERLOAD_PER_ABILITY;

    public static DoubleValue CLAWS_BONUS, CLAWS_MAX_DAMAGE, CLAWS_SPEED;
    public static IntValue ACID_DURATION, ACID_AMPLIFIER;
    public static DoubleValue VAMPIRIC_SHARE, VAMPIRIC_CAP;
    public static DoubleValue CLEAVER_DAMAGE, CLEAVER_MAX_DAMAGE, CLEAVER_LOW_HEALTH, CLEAVER_SPEED, CLEAVER_REACH;
    public static IntValue CLEAVER_ENCHANTMENTS;

    public static DoubleValue CHITIN_ARMOR;
    public static BooleanValue CHITIN_NEEDS_NO_ARMOR;
    public static DoubleValue SPINES_DAMAGE;
    public static IntValue SPINES_DURATION, SPINES_AMPLIFIER;
    public static DoubleValue REGENERATION_PER_SECOND, REGENERATION_EXHAUSTION;
    public static IntValue REGENERATION_MIN_FOOD;
    public static IntValue SHIELD_COOLDOWN, SHIELD_GRACE, SHIELD_DURATION, SHIELD_AMPLIFIER;
    public static DoubleValue SHIELD_RADIUS;

    public static DoubleValue CLIMBING_SPEED, SINEWS_SPEED, SINEWS_JUMP;
    public static DoubleValue DASH_STRENGTH;
    public static IntValue DASH_COOLDOWN, WINGS_COOLDOWN, WINGS_FOOD;
    public static DoubleValue WINGS_FORWARD, WINGS_UP, WINGS_FALL_REDUCTION;

    public static IntValue ECHOLOCATION_RADIUS, VIBRATION_RADIUS, VIBRATION_REPEAT;
    public static IntValue PHEROMONES_DURATION, PHEROMONES_COOLDOWN;

    public static DoubleValue TENTACLE_RANGE, TENTACLE_MAX_HEALTH, TENTACLE_DNA_CHANCE, TENTACLE_BRANCH_CHANCE;
    public static IntValue TENTACLE_COOLDOWN, TENTACLE_PULL, TENTACLE_DNA, TENTACLE_LOOT_LEVEL;
    public static BooleanValue TENTACLE_SNEAK_FOR_PEACEFUL;

    private MutationConfig() {}

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("mutations");
        OVERLOAD_PER_ABILITY = builder.comment("Percent of overload per use of an active ability").defineInRange("overloadPerAbility", 2.0, 0, 100);

        builder.comment("DNA prices. Level N costs 'cost' + 'costGrowth' * (N - 1), rounded up").push("tree");
        for (Mutation mutation : Mutation.values()) {
            builder.push(mutation.id);
            COST.put(mutation, builder.defineInRange("cost", mutation.defaultCost, 0, 100_000));
            if (mutation.maxLevel > 1) {
                COST_GROWTH.put(mutation, builder.defineInRange("costGrowth", mutation.defaultGrowth, 0, 10_000));
            }
            if (mutation.parent != null) {
                PARENT_LEVEL.put(mutation, builder.comment("Needed level of " + mutation.parent.id)
                        .defineInRange("parentLevel", mutation.defaultParentLevel, 1, mutation.parent.maxLevel));
            }
            builder.pop();
        }
        builder.pop();

        builder.push("predator");
        CLAWS_BONUS = builder.comment("Damage the first level of claws adds to a bare hand").defineInRange("clawsBonus", 4.0, 0, 1000);
        CLAWS_MAX_DAMAGE = builder.comment("Damage of a hit at the last level").defineInRange("clawsMaxDamage", 50.0, 1, 2000);
        CLAWS_SPEED = builder.comment("Attacks per second, 4 is a bare hand").defineInRange("clawsAttackSpeed", 2.0, 0.1, 20);
        ACID_DURATION = builder.defineInRange("acidDuration", 100, 1, 72000);
        ACID_AMPLIFIER = builder.comment("Strength of Spore's corrosion, every step takes 10% of armor").defineInRange("acidAmplifier", 1, 0, 9);
        VAMPIRIC_SHARE = builder.comment("Share of the dealt damage that comes back as health").defineInRange("vampiricShare", 0.15, 0, 1);
        VAMPIRIC_CAP = builder.comment("Most health one hit can return").defineInRange("vampiricCap", 4.0, 0, 1000);
        CLEAVER_DAMAGE = builder.comment("Damage of the cleaver arm at the first level").defineInRange("cleaverDamage", 8.0, 1, 2000);
        CLEAVER_MAX_DAMAGE = builder.comment("Damage at the last level").defineInRange("cleaverMaxDamage", 50.0, 1, 2000);
        CLEAVER_LOW_HEALTH = builder.comment("Share of the damage left when the player is almost dead").defineInRange("cleaverLowHealthShare", 0.4, 0, 1);
        CLEAVER_SPEED = builder.comment("Attacks per second").defineInRange("cleaverAttackSpeed", 1.4, 0.1, 20);
        CLEAVER_REACH = builder.comment("Blocks added to the attack range").defineInRange("cleaverReach", 0.5, 0, 16);
        CLEAVER_ENCHANTMENTS = builder.comment("How many different enchantments the cleaver can absorb").defineInRange("cleaverMaxEnchantments", 10, 0, 100);
        builder.pop();

        builder.push("carapace");
        CHITIN_ARMOR = builder.comment("Armor per level").defineInRange("chitinArmor", 4.0, 0, 100);
        CHITIN_NEEDS_NO_ARMOR = builder.comment("Turn chitin off while any armor is worn").define("chitinOnlyWithoutArmor", false);
        SPINES_DAMAGE = builder.defineInRange("spinesDamage", 3.0, 0, 1000);
        SPINES_DURATION = builder.defineInRange("spinesPoisonDuration", 60, 0, 72000);
        SPINES_AMPLIFIER = builder.defineInRange("spinesPoisonAmplifier", 0, 0, 9);
        REGENERATION_PER_SECOND = builder.comment("Health per second").defineInRange("regeneration", 0.5, 0, 100);
        REGENERATION_MIN_FOOD = builder.comment("Works only above this food level").defineInRange("regenerationMinFood", 14, 0, 20);
        REGENERATION_EXHAUSTION = builder.comment("Exhaustion per restored health point, 4 exhaustion is one point of food or saturation")
                .defineInRange("regenerationExhaustion", 3.0, 0, 100);
        SHIELD_COOLDOWN = builder.comment("Cooldown of the spore shield").defineInRange("shieldCooldown", 6000, 0, 1_728_000);
        SHIELD_GRACE = builder.comment("How long damage is ignored after the shield saved the player").defineInRange("shieldGrace", 20, 0, 1200);
        SHIELD_RADIUS = builder.defineInRange("shieldCloudRadius", 5.0, 0, 32);
        SHIELD_DURATION = builder.comment("Poison duration of the cloud").defineInRange("shieldPoisonDuration", 160, 0, 72000);
        SHIELD_AMPLIFIER = builder.defineInRange("shieldPoisonAmplifier", 1, 0, 9);
        builder.pop();

        builder.push("mobility");
        CLIMBING_SPEED = builder.comment("Blocks per tick, a ladder is about 0.12").defineInRange("climbingSpeed", 0.15, 0.01, 1);
        SINEWS_SPEED = builder.comment("0.3 = +30%").defineInRange("sinewsSpeed", 0.3, 0, 10);
        SINEWS_JUMP = builder.comment("Extra jump height in blocks").defineInRange("sinewsJumpHeight", 1.5, 0, 32);
        DASH_STRENGTH = builder.comment("Push of the ground dash in blocks per tick").defineInRange("dashStrength", 1.1, 0, 5);
        DASH_COOLDOWN = builder.defineInRange("dashCooldown", 40, 0, 72000);
        WINGS_COOLDOWN = builder.comment("Cooldown of the wing burst").defineInRange("wingsCooldown", 60, 0, 72000);
        WINGS_FOOD = builder.comment("Food the wing burst takes").defineInRange("wingsFood", 2, 0, 20);
        WINGS_FORWARD = builder.comment("Push of the wing burst along the look").defineInRange("wingsForward", 1.0, 0, 5);
        WINGS_UP = builder.comment("Upward push of the wing burst").defineInRange("wingsUp", 0.7, 0, 5);
        WINGS_FALL_REDUCTION = builder.comment("Share of fall damage the wings take away").defineInRange("wingsFallReduction", 0.5, 0, 1);
        builder.pop();

        builder.push("perception");
        ECHOLOCATION_RADIUS = builder.defineInRange("echolocationRadius", 20, 1, 64);
        VIBRATION_RADIUS = builder.comment("Distance at which elite mobs are felt").defineInRange("vibrationRadius", 64, 1, 128);
        VIBRATION_REPEAT = builder.comment("How long to stay quiet about the same mob").defineInRange("vibrationRepeat", 600, 20, 72000);
        PHEROMONES_DURATION = builder.defineInRange("pheromonesDuration", 600, 20, 72000);
        PHEROMONES_COOLDOWN = builder.comment("Counted from activation").defineInRange("pheromonesCooldown", 2400, 0, 1_728_000);
        builder.pop();

        builder.push("absorption");
        TENTACLE_RANGE = builder.defineInRange("tentacleRange", 5.0, 1, 16);
        TENTACLE_COOLDOWN = builder.defineInRange("tentacleCooldown", 40, 0, 72000);
        TENTACLE_PULL = builder.comment("How long the mob is dragged before it is absorbed").defineInRange("tentaclePullTime", 10, 1, 200);
        TENTACLE_MAX_HEALTH = builder.comment("Mobs with more health than this cannot be absorbed").defineInRange("tentacleMaxHealth", 30.0, 1, 10_000);
        TENTACLE_BRANCH_CHANCE = builder.comment("Chance of absorption DNA").defineInRange("tentacleAbsorptionChance", 0.1, 0, 1);
        TENTACLE_DNA_CHANCE = builder.comment("Chance of DNA of another branch").defineInRange("tentacleDnaChance", 0.35, 0, 1);
        TENTACLE_DNA = builder.comment("How much DNA of another branch one mob gives").defineInRange("tentacleDna", 1, 1, 1000);
        TENTACLE_LOOT_LEVEL = builder.comment("From this level on an absorbed mob gives the loot and experience of a killed one. More than the highest level turns it off")
                .defineInRange("tentacleLootLevel", 3, 1, 100);
        TENTACLE_SNEAK_FOR_PEACEFUL = builder.comment("Hold sneak to absorb peaceful mobs, so that trading and riding still work")
                .define("tentacleSneakForPeaceful", true);
        builder.pop();
        com.Harbinger.sporeaddon.mutation.skill.SkillConfig.define(builder);
        com.Harbinger.sporeaddon.devourer.DevourerConfig.define(builder);
        builder.pop();
    }
}
