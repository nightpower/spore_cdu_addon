package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every node of the mutation tree. The string ids are what is saved with a player and must not change.
 * The numbers here are only defaults, {@link MutationConfig} puts them into the server config.
 */
public enum Mutation {
    CLAWS("claws", DnaBranch.PREDATOR, 50, null, 1, 1, 0.1, true),
    ACID_GLANDS("acid_glands", DnaBranch.PREDATOR, 1, CLAWS, 10, 10, 0, true),
    VAMPIRIC_TENDRILS("vampiric_tendrils", DnaBranch.PREDATOR, 1, ACID_GLANDS, 1, 15, 0, true),
    CLEAVER_ARM("cleaver_arm", DnaBranch.PREDATOR, 50, CLAWS, 5, 2, 0.1, false),

    /** A row of spikes out of the ground. */
    GROUND_SLAM("ground_slam", DnaBranch.PREDATOR, 3, CLEAVER_ARM, 10, 15, 5, false),

    CHITIN("chitin", DnaBranch.CARAPACE, 3, null, 1, 5, 5, true),
    SPINES("spines", DnaBranch.CARAPACE, 1, CHITIN, 1, 10, 0, true),
    REGENERATION("regeneration", DnaBranch.CARAPACE, 1, SPINES, 1, 15, 0, true),
    SPORE_SHIELD("spore_shield", DnaBranch.CARAPACE, 1, REGENERATION, 1, 30, 0, true),

    COCOON("cocoon", DnaBranch.CARAPACE, 3, CHITIN, 3, 15, 5, false),

    CLIMBING("climbing", DnaBranch.MOBILITY, 1, null, 1, 5, 0, true),
    SINEWS("sinews", DnaBranch.MOBILITY, 1, CLIMBING, 1, 10, 0, true),
    SPORE_DASH("spore_dash", DnaBranch.MOBILITY, 1, SINEWS, 1, 15, 0, false),
    WINGS("wings", DnaBranch.MOBILITY, 1, SPORE_DASH, 1, 30, 0, true),

    HARPOON("harpoon", DnaBranch.MOBILITY, 3, SPORE_DASH, 1, 15, 5, false),

    FACET_VISION("facet_vision", DnaBranch.PERCEPTION, 1, null, 1, 5, 0, true),
    ECHOLOCATION("echolocation", DnaBranch.PERCEPTION, 1, FACET_VISION, 1, 10, 0, true),
    VIBRATION_SENSE("vibration_sense", DnaBranch.PERCEPTION, 1, ECHOLOCATION, 1, 15, 0, true),
    PHEROMONES("pheromones", DnaBranch.PERCEPTION, 1, VIBRATION_SENSE, 1, 30, 0, false),

    HEARTBEAT("heartbeat", DnaBranch.PERCEPTION, 3, ECHOLOCATION, 1, 15, 5, false),

    /** A flower whose spores turn infected mobs to the side of the player. */
    MANDARA("mandara", DnaBranch.PERCEPTION, 5, PHEROMONES, 1, 30, 10, false),

    /** A hand of roots that feels for ore behind a wall and along infected ground. */
    ORE_SENSE("ore_sense", DnaBranch.PERCEPTION, 3, ECHOLOCATION, 1, 10, 10, false),

    // The first level is free, the other nine take DNA that only comes from absorbing mobs
    TENTACLE("tentacle", DnaBranch.ABSORPTION, 10, null, 1, 0, 0.1, true),
    ABSORPTION_CONTROL("absorption_control", DnaBranch.ABSORPTION, 1, TENTACLE, 10, 1, 0, false),

    /** Keeps an ability of what was absorbed, one for each level. */
    FLESH_MEMORY("flesh_memory", DnaBranch.ABSORPTION, 3, TENTACLE, 3, 3, 2, false),

    // The devourer: a branch of its own that lives on absorption DNA. Never switched off, or hunger would mean nothing
    DEVOURER("devourer", DnaBranch.ABSORPTION, 1, null, 1, 5, 0, false),
    GRIP("grip", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 2, false),
    DIGESTION("digestion", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 2, false),
    WEAPON_REPAIR("weapon_repair", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 1, false),
    ARMOR_REPAIR("armor_repair", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 1, false),
    FURY("fury", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 2, false),
    FULL_RESTORATION("full_restoration", DnaBranch.ABSORPTION, 1, ARMOR_REPAIR, 3, 15, 0, false),
    DIVINE_HUNGER("divine_hunger", DnaBranch.ABSORPTION, 1, FULL_RESTORATION, 1, 30, 0, false),
    /** Needs the whole branch, because {@link #DIVINE_HUNGER} does. */
    HUNGER_BURST("hunger_burst", DnaBranch.ABSORPTION, 5, DIVINE_HUNGER, 1, 5, 3, false),
    /** Small fighters torn from the player's own flesh for a part of the hunger bar. */
    OFFSPRING("offspring", DnaBranch.ABSORPTION, 3, DEVOURER, 1, 3, 2, false);

    private static final Map<String, Mutation> BY_ID = new HashMap<>();

    static {
        for (Mutation mutation : values()) BY_ID.put(mutation.id, mutation);
    }

    public final String id;
    public final DnaBranch branch;
    public final int maxLevel;
    @Nullable
    public final Mutation parent;
    /** Whether the player may switch it off without losing it. */
    public final boolean toggleable;
    final int defaultParentLevel;
    final int defaultCost;
    final double defaultGrowth;

    Mutation(String id, DnaBranch branch, int maxLevel, @Nullable Mutation parent, int parentLevel, int cost, double growth, boolean toggleable) {
        this.id = id;
        this.branch = branch;
        this.maxLevel = maxLevel;
        this.parent = parent;
        this.defaultParentLevel = parentLevel;
        this.defaultCost = cost;
        this.defaultGrowth = growth;
        this.toggleable = toggleable;
    }

    /** Part of the devourer branch. */
    public boolean isDevourer() { return ordinal() >= DEVOURER.ordinal(); }

    /** Mutations that have to be fully grown besides the parent. */
    public List<Mutation> alsoNeeds() {
        return switch (this) {
            case FULL_RESTORATION -> List.of(GRIP);
            case DIVINE_HUNGER -> List.of(DIGESTION, WEAPON_REPAIR, FURY);
            default -> List.of();
        };
    }

    @Nullable
    public static Mutation byId(String id) { return BY_ID.get(id); }

    /** Level of the parent needed before this one can be unlocked. */
    public int parentLevel() {
        return parent == null ? 0 : MutationConfig.PARENT_LEVEL.get(this).get();
    }

    /** DNA of {@link #branch} it takes to go from {@code level - 1} to {@code level}. */
    public int cost(int level) {
        double growth = maxLevel == 1 ? 0 : MutationConfig.COST_GROWTH.get(this).get();
        // The small subtraction keeps 0.1 * 30 from being rounded up to 4
        return MutationConfig.COST.get(this).get() + (int) Math.ceil(growth * (level - 1) - 1.0E-6);
    }

    public Component title() { return Component.translatable("mutation.sporeaddon." + id); }
}
