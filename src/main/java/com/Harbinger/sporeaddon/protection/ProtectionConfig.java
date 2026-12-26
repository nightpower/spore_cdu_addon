package com.Harbinger.sporeaddon.protection;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of the protective blocks, part of the server config. */
public final class ProtectionConfig {
    static final int MAX_SIDE = 8, MAX_UP = 32;

    private static final IntValue[] SIDE = new IntValue[ProtectiveBlock.Tier.values().length];
    private static final IntValue[] UP = new IntValue[ProtectiveBlock.Tier.values().length];
    public static DoubleValue DAMAGE, BOSS_DAMAGE;

    private ProtectionConfig() {}

    static int side(ProtectiveBlock.Tier tier) { return SIDE[tier.ordinal()].get(); }

    static int up(ProtectiveBlock.Tier tier) { return UP[tier.ordinal()].get(); }

    public static void define(ModConfigSpec.Builder builder) {
        builder.push("protective_blocks");
        int[] side = {1, 2, 4}, up = {3, 6, 12};
        for (ProtectiveBlock.Tier tier : ProtectiveBlock.Tier.values()) {
            int i = tier.ordinal();
            String name = tier.name().toLowerCase(java.util.Locale.ROOT);
            SIDE[i] = builder.comment("Blocks to the sides and below that are kept free of infection").defineInRange(name + "Side", side[i], 0, MAX_SIDE);
            UP[i] = builder.comment("Blocks above that are kept free of infection").defineInRange(name + "Up", up[i], 1, MAX_UP);
        }
        DAMAGE = builder.comment("Part of its maximum health a Spore mob loses every second on the purifying block")
                .defineInRange("purifyingDamage", 0.1, 0, 1);
        BOSS_DAMAGE = builder.comment("The same for bosses").defineInRange("purifyingBossDamage", 0.02, 0, 1);
        builder.pop();
    }
}
