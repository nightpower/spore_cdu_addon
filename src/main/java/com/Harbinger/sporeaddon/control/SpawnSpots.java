package com.Harbinger.sporeaddon.control;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Finds free ground around a point, on the same floor where possible. */
public final class SpawnSpots {
    private static final int TRIES = 24;

    private SpawnSpots() {}

    @Nullable
    public static Vec3 near(ServerLevel level, EntityType<?> type, Vec3 center, double minRadius, double maxRadius, int height) {
        RandomSource random = level.random;
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double radius = Mth.lerp(random.nextDouble(), minRadius, maxRadius);
            Vec3 spot = ground(level, type, center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius, height);
            if (spot != null) return spot;
        }
        return null;
    }

    /** The free spot on solid ground closest to a height, at most {@code height} blocks up or down. */
    @Nullable
    static Vec3 ground(ServerLevel level, EntityType<?> type, double x, double y, double z, int height) {
        BlockPos column = BlockPos.containing(x, y, z);
        if (!level.isLoaded(column)) return null;
        for (int i = 0; i <= height * 2; i++) {
            BlockPos pos = column.above((i + 1) / 2 * (i % 2 == 0 ? -1 : 1));
            Vec3 spot = pos.getBottomCenter();
            if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    && level.noCollision(type.getSpawnAABB(spot.x, spot.y, spot.z))) return spot;
        }
        return null;
    }
}
