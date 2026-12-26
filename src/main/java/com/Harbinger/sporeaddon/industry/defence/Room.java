package com.Harbinger.sporeaddon.industry.defence;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/** The space that air fills from one point. Not closed if it is larger than allowed or leads into unloaded chunks. */
record Room(boolean closed, LongSet cells, AABB bounds) {
    static final Room NONE = new Room(false, LongSets.EMPTY_SET, new AABB(0, 0, 0, 0, 0, 0));
    private static final Direction[] SIDES = Direction.values();

    static Room find(ServerLevel level, BlockPos start, int limit) {
        if (!level.isLoaded(start) || isWall(level, start, level.getBlockState(start))) return NONE;
        LongOpenHashSet cells = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(), next = new BlockPos.MutableBlockPos();
        int minX = start.getX(), minY = start.getY(), minZ = start.getZ(), maxX = minX, maxY = minY, maxZ = minZ;
        cells.add(start.asLong());
        queue.enqueue(start.asLong());
        while (!queue.isEmpty()) {
            pos.set(queue.dequeueLong());
            minX = Math.min(minX, pos.getX()); maxX = Math.max(maxX, pos.getX());
            minY = Math.min(minY, pos.getY()); maxY = Math.max(maxY, pos.getY());
            minZ = Math.min(minZ, pos.getZ()); maxZ = Math.max(maxZ, pos.getZ());
            VoxelShape here = level.getBlockState(pos).getCollisionShape(level, pos);
            for (Direction side : SIDES) {
                next.setWithOffset(pos, side);
                long key = next.asLong();
                if (cells.contains(key) || !here.isEmpty() && Block.isFaceFull(here, side)) continue;
                if (level.isOutsideBuildHeight(next) || !level.isLoaded(next)) return NONE;
                BlockState state = level.getBlockState(next);
                if (!state.isAir() && (isWall(level, next, state)
                        || Block.isFaceFull(state.getCollisionShape(level, next), side.getOpposite()))) continue;
                if (cells.size() >= limit) return NONE;
                cells.add(key);
                queue.enqueue(key);
            }
        }
        return new Room(true, cells, new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1));
    }

    /** Panes touch each other in the middle of the block, so no side of them is full. */
    private static boolean isWall(ServerLevel level, BlockPos pos, BlockState state) {
        return state.is(Tags.Blocks.GLASS_PANES) || state.isCollisionShapeFullBlock(level, pos);
    }

    int volume() { return cells.size(); }

    /** Also for solid machines that stand in the room or in its walls. */
    boolean reaches(BlockPos pos) {
        if (cells.contains(pos.asLong())) return true;
        for (Direction side : SIDES) {
            if (cells.contains(BlockPos.offset(pos.asLong(), side))) return true;
        }
        return false;
    }
}
