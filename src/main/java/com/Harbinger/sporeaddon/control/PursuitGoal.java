package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Goes straight for the copied player at any distance, digs through what is in the way and hits them. */
public class PursuitGoal extends Goal {
    private static final double WAYPOINT_DISTANCE = 20;
    private static final int REPATH_INTERVAL = 10;
    private static final int ATTACK_INTERVAL = 20;
    private static final int MIN_BREAK_TICKS = 4;
    private static final double REACH_ABOVE = 1.5;

    private final PlayerCopyMob mob;
    private int repath;
    private int attackCooldown;
    @Nullable
    private BlockPos breaking;
    private float breakProgress;

    public PursuitGoal(PlayerCopyMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        ServerPlayer owner = mob.owner();
        return owner != null && owner.isAlive() && owner.level() == mob.level();
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        stopBreaking();
        repath = 0;
    }

    @Override
    public void tick() {
        ServerPlayer owner = mob.owner();
        if (owner == null) return;
        mob.getLookControl().setLookAt(owner, 30, 30);
        if (--repath <= 0) {
            repath = REPATH_INTERVAL;
            moveToward(owner);
        }
        // Without a path it still pushes on in a straight line
        if (mob.getNavigation().isDone()) mob.getMoveControl().setWantedPosition(owner.getX(), owner.getY(), owner.getZ(), 1);

        if (attackCooldown > 0) attackCooldown--;
        boolean inReach = mob.isWithinMeleeAttackRange(owner);
        if (inReach && attackCooldown == 0 && mob.canAttack(owner) && mob.getSensing().hasLineOfSight(owner)) {
            attackCooldown = ATTACK_INTERVAL;
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(owner);
        }
        breakThrough(owner);
    }

    private void moveToward(ServerPlayer owner) {
        Vec3 target = owner.position();
        Vec3 offset = target.subtract(mob.position());
        // The path finder does not look further than the follow range
        if (offset.lengthSqr() > WAYPOINT_DISTANCE * WAYPOINT_DISTANCE) {
            target = mob.position().add(offset.normalize().scale(WAYPOINT_DISTANCE));
        }
        Path path = mob.getNavigation().createPath(BlockPos.containing(target), 1);
        if (path != null) mob.getNavigation().moveTo(path, 1);
    }

    private void breakThrough(ServerPlayer owner) {
        Path path = mob.getNavigation().getPath();
        boolean blocked = mob.horizontalCollision || path == null || path.isDone() || !path.canReach();
        BlockPos obstacle = blocked ? findObstacle(owner) : null;
        if (obstacle == null) {
            stopBreaking();
            return;
        }
        if (!obstacle.equals(breaking)) {
            stopBreaking();
            breaking = obstacle;
        }
        ServerLevel level = (ServerLevel) mob.level();
        BlockState state = level.getBlockState(obstacle);
        float ticks = Math.max(MIN_BREAK_TICKS, state.getDestroySpeed(level, obstacle) * AddonConfig.BREAK_TICKS_PER_HARDNESS.get());
        breakProgress += 1 / ticks;
        if (mob.tickCount % 6 == 0) mob.swing(InteractionHand.MAIN_HAND);
        if (breakProgress < 1) {
            level.destroyBlockProgress(mob.getId(), obstacle, (int) (breakProgress * 10));
            return;
        }
        stopBreaking();
        // Claim mods listen to this event
        if (EventHooks.onEntityDestroyBlock(mob, obstacle, state)) level.destroyBlock(obstacle, true, mob);
        repath = 0;
    }

    private void stopBreaking() {
        if (breaking != null) mob.level().destroyBlockProgress(mob.getId(), breaking, -1);
        breaking = null;
        breakProgress = 0;
    }

    @Nullable
    private BlockPos findObstacle(ServerPlayer owner) {
        double dx = owner.getX() - mob.getX(), dy = owner.getY() - mob.getY(), dz = owner.getZ() - mob.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        BlockPos feet = mob.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        if (dy < -1 && horizontal < 2.5) candidates.add(mob.getOnPos());
        if (dy > REACH_ABOVE) candidates.add(feet.above(2));
        if (horizontal > 0.5) {
            BlockPos ahead = Math.abs(dx) > Math.abs(dz)
                    ? feet.offset(Mth.sign(dx), 0, 0) : feet.offset(0, 0, Mth.sign(dz));
            BlockPos diagonal = BlockPos.containing(mob.getX() + dx / horizontal, mob.getY(), mob.getZ() + dz / horizontal);
            for (BlockPos pos : List.of(ahead, diagonal)) {
                candidates.add(pos.above());
                // It climbs when the player is higher, otherwise it would cut its own wall
                if (dy <= REACH_ABOVE) candidates.add(pos);
            }
        }
        for (BlockPos pos : candidates) {
            if (!pos.equals(feet) && canBreak(pos)) return pos;
        }
        return null;
    }

    /** Whether this mob may dig through a block. */
    public boolean canBreak(BlockPos pos) {
        ServerLevel level = (ServerLevel) mob.level();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) return false;
        if (!AddonConfig.DOPPELGANGER_BREAKS_BLOCKS.get() || !EventHooks.canEntityGrief(level, mob)) return false;
        return BlockRules.isBreakable(level, pos, state, AddonConfig.DOPPELGANGER_MAX_HARDNESS.get())
                && (AddonConfig.DOPPELGANGER_BREAKS_CONTAINERS.get() || !BlockRules.hasData(level, pos, state));
    }
}
