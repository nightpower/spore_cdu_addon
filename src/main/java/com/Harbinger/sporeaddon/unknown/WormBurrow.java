package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** The way of a worm under the ground: it digs in, crawls to its prey, shakes the ground as a warning and bursts out. Runs on the server. */
final class WormBurrow {
    enum Phase {
        NONE(0), DIG(20), UNDER(200), WARN(22), EMERGE(14);

        final int ticks;

        Phase(int ticks) { this.ticks = ticks; }

        boolean hidden() { return this == UNDER || this == WARN; }
    }

    private static final int SEARCH_RADIUS = 4;

    private final FleshWorm worm;
    private int ticks, cooldown;
    /** The point on the ground above the worm, and where it dug in. */
    private Vec3 spot = Vec3.ZERO, start = Vec3.ZERO;

    WormBurrow(FleshWorm worm) { this.worm = worm; }

    boolean isReady() { return cooldown <= 0 && worm.burrowPhase() == Phase.NONE; }

    boolean start() {
        if (!UnknownConfig.WORM_BURROWS.get() || !isReady() || !worm.onGround() || worm.isPassenger() || worm.isStriking()) return false;
        if (!isDiggable((ServerLevel) worm.level(), worm.getOnPos())) return false;
        spot = start = worm.position();
        enter(Phase.DIG);
        worm.getNavigation().stop();
        worm.playSound(SoundEvents.WARDEN_DIG, 1 + worm.size() * 0.3F, 1.3F - worm.size() * 0.12F);
        return true;
    }

    void tick(ServerLevel level) {
        Phase phase = worm.burrowPhase();
        if (phase == Phase.NONE) {
            cooldown--;
            return;
        }
        ticks++;
        worm.setDeltaMovement(Vec3.ZERO);
        worm.fallDistance = 0;
        shakeGround(level, phase);
        switch (phase) {
            case DIG -> { if (ticks >= phase.ticks) enter(Phase.UNDER); }
            case UNDER -> crawl(level);
            case WARN -> { if (ticks >= phase.ticks) burstOut(level); }
            case EMERGE -> {
                if (ticks < phase.ticks) return;
                enter(Phase.NONE);
                cooldown = UnknownConfig.WORM_BURROW_COOLDOWN.get();
            }
        }
        if (worm.burrowPhase().hidden()) worm.setPos(spot.x, spot.y - worm.getBbHeight() - 1, spot.z);
    }

    private void enter(Phase phase) {
        worm.setBurrowPhase(phase);
        ticks = 0;
    }

    private void crawl(ServerLevel level) {
        LivingEntity target = worm.getTarget();
        boolean arrived = target == null || !target.isAlive() || ticks >= Phase.UNDER.ticks;
        if (!arrived) {
            Vec3 way = target.position().subtract(spot);
            double distance = way.horizontalDistance(), speed = 0.45 + 0.06 * worm.stage();
            Vec3 next = distance <= speed ? target.position() : spot.add(way.scale(speed / distance));
            // Protective blocks stop it under the ground as well
            if (!level.isLoaded(BlockPos.containing(next)) || Protection.covers(level, BlockPos.containing(next))) arrived = true;
            else {
                spot = next;
                worm.setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
                worm.setYBodyRot(worm.getYRot());
                arrived = distance <= speed;
            }
        }
        if (!arrived) return;
        Vec3 exit = findExit(level);
        // Keeps following prey that stands where there is no way out
        if (exit == null && target != null && target.isAlive() && ticks < Phase.UNDER.ticks && !Protection.covers(level, target.blockPosition())) return;
        spot = exit != null ? exit : start;
        enter(Phase.WARN);
    }

    private void burstOut(ServerLevel level) {
        enter(Phase.EMERGE);
        worm.setPos(spot);
        worm.eatBlocks(worm.getBoundingBox());
        worm.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.5F, 0.6F);
        worm.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.5F + worm.size() * 0.2F, 0.6F);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, worm.getBoundingBox().inflate(0.3 + worm.size() * 0.4, 0.5, 0.3 + worm.size() * 0.4),
                prey -> prey.isAlive() && FleshWorm.isPrey(prey))) {
            if (!worm.doHurtTarget(victim)) continue;
            victim.push(0, 0.45 + 0.08 * worm.size(), 0);
            victim.hurtMarked = true;
        }
        worm.onBurstOut(level);
    }

    /** Dirt flies up where the worm crawls, much more of it right before it comes out. */
    private void shakeGround(ServerLevel level, Phase phase) {
        boolean warn = phase != Phase.UNDER;
        if (!warn && ticks % 2 != 0) return;
        double ground = groundNear(level, spot, 12);
        if (Double.isNaN(ground)) return;
        BlockState state = level.getBlockState(BlockPos.containing(spot.x, ground - 0.5, spot.z));
        double width = worm.getBbWidth() * (warn ? 0.6 : 0.35);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), spot.x, ground + 0.1, spot.z,
                (int) ((warn ? 10 : 6) * (1 + worm.size())), width, 0.1, width, 0.15);
        if (ticks % 6 == 0) level.playSound(null, spot.x, ground, spot.z, state.getSoundType().getBreakSound(), worm.getSoundSource(), 0.8F + worm.size() * 0.3F, 0.5F);
    }

    /** The nearest place around where the worm fits. */
    @Nullable
    private Vec3 findExit(ServerLevel level) {
        for (int radius = 0; radius <= SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    double x = spot.x + dx, z = spot.z + dz, y = groundNear(level, new Vec3(x, spot.y, z), 4);
                    if (Double.isNaN(y)) continue;
                    if (!isDiggable(level, BlockPos.containing(x, y - 0.5, z)) || Protection.covers(level, BlockPos.containing(x, y, z))) continue;
                    if (fits(level, worm.getDimensions(worm.getPose()).makeBoundingBox(x, y, z).deflate(1.0E-3))) return new Vec3(x, y, z);
                }
            }
        }
        return null;
    }

    private boolean fits(ServerLevel level, AABB box) {
        if (level.noBlockCollision(null, box)) return true;
        return BlockPos.betweenClosedStream(box).allMatch(pos -> level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || worm.canEat(level, pos));
    }

    /** Height of the closest ground above or below a point, NaN when there is none. */
    private static double groundNear(ServerLevel level, Vec3 point, int range) {
        BlockPos middle = BlockPos.containing(point.x, point.y + 0.1, point.z);
        for (int i = 0; i <= range; i++) {
            for (int side = 1; side >= -1; side -= 2) {
                BlockPos pos = middle.above(i * side), below = pos.below();
                if (!level.getBlockState(pos).blocksMotion() && level.getBlockState(below).blocksMotion()) {
                    double top = level.getBlockState(below).getCollisionShape(level, below).max(net.minecraft.core.Direction.Axis.Y);
                    if (top > 0) return below.getY() + top;
                }
            }
        }
        return Double.NaN;
    }

    private static boolean isDiggable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.blocksMotion() && state.getDestroySpeed(level, pos) >= 0 && !Protection.covers(level, pos.above());
    }

    void save(CompoundTag tag) {
        tag.putInt("burrow_cooldown", cooldown);
        if (worm.burrowPhase() == Phase.NONE) return;
        tag.putInt("burrow_phase", worm.burrowPhase().ordinal());
        tag.putInt("burrow_ticks", ticks);
        saveVec(tag, "burrow_spot", spot);
        saveVec(tag, "burrow_start", start);
    }

    void load(CompoundTag tag) {
        cooldown = tag.getInt("burrow_cooldown");
        worm.setBurrowPhase(Phase.values()[Mth.clamp(tag.getInt("burrow_phase"), 0, Phase.values().length - 1)]);
        ticks = tag.getInt("burrow_ticks");
        spot = loadVec(tag, "burrow_spot");
        start = loadVec(tag, "burrow_start");
    }

    private static void saveVec(CompoundTag tag, String key, Vec3 vec) {
        tag.putDouble(key + "_x", vec.x);
        tag.putDouble(key + "_y", vec.y);
        tag.putDouble(key + "_z", vec.z);
    }

    private static Vec3 loadVec(CompoundTag tag, String key) { return new Vec3(tag.getDouble(key + "_x"), tag.getDouble(key + "_y"), tag.getDouble(key + "_z")); }
}
