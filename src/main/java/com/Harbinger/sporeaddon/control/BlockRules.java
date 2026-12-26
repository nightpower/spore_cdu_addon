package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What the doppelganger and the nest are never allowed to touch. */
public final class BlockRules {
    /** Empty by default, for data packs and servers. */
    public static final TagKey<Block> PROTECTED =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "control_protected"));

    private BlockRules() {}

    /** Unbreakable blocks, blocks harder than the limit, tagged blocks and anything outside the world stay. */
    public static boolean isBreakable(ServerLevel level, BlockPos pos, BlockState state, double maxHardness) {
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= maxHardness && !state.is(PROTECTED)
                && !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos);
    }

    /** Chests, machines and everything else that stores data. */
    public static boolean hasData(ServerLevel level, BlockPos pos, BlockState state) {
        return state.hasBlockEntity() || level.getBlockEntity(pos) != null;
    }
}
