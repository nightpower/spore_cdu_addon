package com.Harbinger.sporeaddon.industry.reactor;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.InfectionDelay;
import com.Harbinger.sporeaddon.control.NestBuilder;
import com.Harbinger.sporeaddon.protection.Protection;
import com.Harbinger.sporeaddon.unknown.FleshChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What comes out of machines of flesh when they are treated badly. */
final class Outbreak {
    private static final int TRIES = 40, RADIUS = 4;

    private Outbreak() {}

    static boolean isPossible(ServerLevel level, BlockPos pos) { return InfectionDelay.hasStarted(level) && !Protection.covers(level, pos); }

    static boolean nest(ServerLevel level, BlockPos machine) {
        if (!isPossible(level, machine)) return false;
        Vec3 spot = spot(level, com.Harbinger.Spore.core.Sentities.MOUND.get(), machine);
        FleshChunk source = AddonEntities.FLESH_CHUNK.get().create(level);
        if (spot == null || source == null) return false;
        source.moveTo(spot);
        return NestBuilder.plantMound(level, source, spot, 1, null) != null;
    }

    static boolean worm(ServerLevel level, BlockPos machine) {
        if (!isPossible(level, machine)) return false;
        Vec3 spot = spot(level, AddonEntities.FLESH_WORM.get(), machine);
        return spot != null && AddonEntities.FLESH_WORM.get().spawn(level, BlockPos.containing(spot), MobSpawnType.MOB_SUMMONED) != null;
    }

    /** Free ground beside the machine that no protective block covers. */
    @Nullable
    private static Vec3 spot(ServerLevel level, EntityType<?> type, BlockPos machine) {
        for (int i = 0; i < TRIES; i++) {
            BlockPos column = machine.offset(level.random.nextInt(2 * RADIUS + 1) - RADIUS, 0, level.random.nextInt(2 * RADIUS + 1) - RADIUS);
            for (int y = 1; y >= -RADIUS; y--) {
                BlockPos pos = column.above(y);
                Vec3 spot = pos.getBottomCenter();
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && level.noCollision(type.getSpawnAABB(spot.x, spot.y, spot.z)) && !Protection.covers(level, pos)) return spot;
            }
        }
        return null;
    }
}
