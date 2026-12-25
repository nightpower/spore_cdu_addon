package com.Harbinger.sporeaddon.control;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;

/**
 * The 30x30x25 shape of the Super Nest: a hollow dome of biomass with four entrances and a pedestal for the heart.
 * Every block depends only on its index and the seed, so building can stop and go on after a restart.
 */
public final class NestBuilder {
    public static final int WIDTH = 30, HEIGHT = 25;
    public static final int TOTAL = WIDTH * WIDTH * HEIGHT;
    private static final int DEPTH = 4;
    private static final double RADIUS = WIDTH / 2.0, WALL = 2;
    private static final int UPDATE = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;

    private NestBuilder() {}

    /** Places up to {@code budget} blocks and returns the index to go on from. Waits while a chunk is not loaded. */
    static int place(ServerLevel level, LivingEntity heart, BlockPos center, long seed, int index, int budget) {
        for (int end = Math.min(TOTAL, index + budget); index < end; index++) {
            int x = index % WIDTH - WIDTH / 2;
            int z = index / WIDTH % WIDTH - WIDTH / 2;
            int y = index / (WIDTH * WIDTH) - DEPTH;
            BlockPos pos = center.offset(x, y, z);
            if (!level.isLoaded(pos)) return index;
            BlockState state = shape(x, y, z, Mth.murmurHash3Mixer((int) (seed ^ index * 31L)));
            if (state != null) replace(level, heart, pos, state);
        }
        return index;
    }

    static void replace(ServerLevel level, LivingEntity heart, BlockPos pos, BlockState state) {
        BlockState old = level.getBlockState(pos);
        if (old == state || !canReplace(level, pos, old)) return;
        if (!old.isAir() && !EventHooks.onEntityDestroyBlock(heart, pos, old)) return;
        level.setBlock(pos, state, UPDATE);
    }

    /** Chests, machines, unbreakable and too hard blocks stay where they are. */
    public static boolean canReplace(ServerLevel level, BlockPos pos, BlockState old) {
        if (BlockRules.hasData(level, pos, old)) return false;
        // Without mob griefing the nest only grows into free space
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && !old.canBeReplaced()) return false;
        return BlockRules.isBreakable(level, pos, old, AddonConfig.NEST_MAX_HARDNESS.get()) || old.liquid() && !level.isOutsideBuildHeight(pos);
    }

    /** The block at an offset from the heart's floor, null where the world is left alone. */
    @Nullable
    private static BlockState shape(int x, int y, int z, int hash) {
        int roll = Math.floorMod(hash, 100);
        double r2 = Mth.square(x + 0.5) + Mth.square(z + 0.5);
        int top = HEIGHT - DEPTH;
        if (y < 0) return inside(r2, y, RADIUS, DEPTH + 0.5) ? flesh(roll) : null;
        if (!inside(r2, y, RADIUS, top)) return null;

        boolean entrance = y < 5 && (Math.abs(x + 0.5) < 2 || Math.abs(z + 0.5) < 2);
        if (!inside(r2, y, RADIUS - WALL, top - WALL)) {
            if (entrance) return Blocks.AIR.defaultBlockState();
            if (roll < 4) return Blocks.SHROOMLIGHT.defaultBlockState();
            return roll < 16 ? Sblocks.MEMBRANE_BLOCK.get().defaultBlockState() : flesh(roll);
        }
        if (y == 0 && r2 < 9) return Sblocks.CALCIFIED_BIOMASS_BLOCK.get().defaultBlockState();
        // Four pillars between the entrances
        if (Mth.square(Math.abs(x + 0.5) - 6) + Mth.square(Math.abs(z + 0.5) - 6) < 2) {
            return (roll < 50 ? Sblocks.CALCIFIED_BIOMASS_BLOCK : Sblocks.FUNGAL_SHELL).get().defaultBlockState();
        }
        if (y == 0 && !entrance && roll < 12) {
            return (roll < 4 ? Sblocks.GROWTHS_BIG : Sblocks.GROWTHS_SMALL).get().defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    private static boolean inside(double r2, int y, double radius, double height) {
        return r2 / (radius * radius) + y * y / (height * height) <= 1;
    }

    private static BlockState flesh(int roll) {
        return (roll < 50 ? Sblocks.BIOMASS_BLOCK : roll < 72 ? Sblocks.ROOTED_BIOMASS
                : roll < 88 ? Sblocks.SICKEN_BIOMASS_BLOCK : Sblocks.MYCELIUM_BLOCK).get().defaultBlockState();
    }
}
