package com.Harbinger.sporeaddon.industry;

import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Sounds and smells of a factory that make infected come to it. */
public final class InfectedCall {
    private InfectedCall() {}

    /**
     * Sends idle Spore mobs to a place.
     *
     * @return how many of them set off
     */
    public static int attract(ServerLevel level, BlockPos pos, int radius) {
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(radius),
                mob -> SporeMobs.isSpore(mob) && mob.isAlive() && mob.getTarget() == null && !mob.isNoAi());
        int called = 0;
        for (Mob mob : mobs) {
            if (mob.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.1)) {
                called++;
                if (mob instanceof FleshWorm worm) worm.lure();
            }
        }
        return called;
    }
}
