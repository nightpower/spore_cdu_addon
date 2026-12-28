package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * A worm grown enough to infect the Nether goes for the nearest portal and eats its way there. Prey and everything that
 * lures infected come first, and a portal that a protective block covers is left alone.
 */
final class PortalGoal extends Goal {
    private static final int SEARCH_INTERVAL = 100, BITE_INTERVAL = 10, GUARD = 4;
    /** The bigger ones do not fit into the frame, so it is enough to touch the portal. */
    private static final double TOUCH = 0.6;

    private final FleshWorm worm;
    @Nullable
    private BlockPos portal;
    private int searchDelay, pathDelay;

    PortalGoal(FleshWorm worm) {
        this.worm = worm;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (searchDelay > 0) searchDelay--;
        if (searchDelay > 0 || !isFree() || !(worm.level() instanceof ServerLevel level)) return false;
        // Goals are asked only every other tick
        searchDelay = SEARCH_INTERVAL / 2;
        portal = find(level);
        return portal != null;
    }

    @Override
    public boolean canContinueToUse() { return isFree() && portal != null && isOpen((ServerLevel) worm.level(), portal); }

    private boolean isFree() {
        return UnknownConfig.WORM_SEEKS_PORTALS.get() && worm.level().dimension() == Level.OVERWORLD
                && worm.stage() >= UnknownConfig.NETHER_BLIGHT_STAGE.get() && !worm.isBurrowing() && !worm.isOnPortalCooldown()
                && (worm.getTarget() == null || !worm.getTarget().isAlive()) && worm.getSearchPos() == null && !worm.isLured();
    }

    @Nullable
    private BlockPos find(ServerLevel level) {
        return level.getPoiManager().findClosest(type -> type.is(PoiTypes.NETHER_PORTAL), pos -> isOpen(level, pos) && !isGuarded(level, pos),
                worm.blockPosition(), UnknownConfig.PORTAL_RANGE.get(), PoiManager.Occupancy.ANY).orElse(null);
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
                && level.getBlockState(pos).is(Blocks.NETHER_PORTAL);
    }

    /** A protective block that reaches any part of the portal guards all of it. */
    private static boolean isGuarded(ServerLevel level, BlockPos portal) {
        for (BlockPos part : BlockPos.betweenClosed(portal.offset(-GUARD, -GUARD, -GUARD), portal.offset(GUARD, GUARD, GUARD))) {
            if (level.isLoaded(part) && level.getBlockState(part).is(Blocks.NETHER_PORTAL) && Protection.covers(level, part)) return true;
        }
        return false;
    }

    @Override
    public void start() { pathDelay = 0; }

    @Override
    public void stop() {
        // Whoever has called it in the meantime has set its way already
        if (!worm.isLured()) worm.getNavigation().stop();
        portal = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        Vec3 goal = portal.getBottomCenter();
        worm.getLookControl().setLookAt(goal.x, goal.y + 1, goal.z, 30, 30);
        if (worm.getBoundingBox().inflate(TOUCH).intersects(new AABB(portal))) {
            worm.setAsInsidePortal((NetherPortalBlock) Blocks.NETHER_PORTAL, portal);
            return;
        }
        if (--pathDelay <= 0) {
            pathDelay = 20;
            if (isGuarded((ServerLevel) worm.level(), portal)) {
                portal = null;
                return;
            }
            worm.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.3);
        }
        Path path = worm.getNavigation().getPath();
        boolean blocked = worm.horizontalCollision || path == null || path.isDone() || !path.canReach();
        if (worm.getNavigation().isDone()) worm.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, 1.3);
        if (blocked && worm.tickCount % BITE_INTERVAL == 0) worm.biteThrough(goal);
    }
}
