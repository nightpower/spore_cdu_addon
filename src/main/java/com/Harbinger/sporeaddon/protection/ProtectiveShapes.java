package com.Harbinger.sporeaddon.protection;

import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.protection.Protective.Tier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Glass, door, slab and stairs of one tier. */
public record ProtectiveShapes(Supplier<Block> glass, Supplier<Block> door, Supplier<Block> slab, Supplier<Block> stairs) {
    private static final Map<Tier, ProtectiveShapes> ALL = new EnumMap<>(Tier.class);

    public static ProtectiveShapes of(Tier tier) { return ALL.get(tier); }

    public static Collection<ProtectiveShapes> all() { return ALL.values(); }

    public List<Supplier<Block>> blocks() { return List.of(glass, door, slab, stairs); }

    /** Call once after the full blocks and their items were added to the registers. */
    public static void register() {
        register(Tier.STERILE, "sterile", AddonBlocks.STERILE_BLOCK);
        register(Tier.REINFORCED, "reinforced_sterile", AddonBlocks.REINFORCED_STERILE_BLOCK);
        register(Tier.PURIFYING, "purifying", AddonBlocks.PURIFYING_BLOCK);
    }

    private static void register(Tier tier, String name, Supplier<Block> full) {
        ALL.put(tier, new ProtectiveShapes(
                add(tier, name + "_glass", () -> new ProtectiveGlass(tier)),
                add(tier, name + "_door", () -> new ProtectiveDoor(tier)),
                add(tier, name + "_slab", () -> new ProtectiveSlab(tier)),
                add(tier, name + "_stairs", () -> new ProtectiveStairs(tier, full.get().defaultBlockState()))));
    }

    private static Supplier<Block> add(Tier tier, String name, Supplier<Block> factory) {
        Supplier<Block> block = AddonBlocks.BLOCKS.register(name, factory);
        AddonItems.ITEMS.register(name, () -> {
            Item.Properties properties = tier == Tier.PURIFYING ? new Item.Properties().fireResistant() : new Item.Properties();
            return block.get() instanceof ProtectiveDoor ? new DoubleHighBlockItem(block.get(), properties) : new BlockItem(block.get(), properties);
        });
        return block;
    }
}
