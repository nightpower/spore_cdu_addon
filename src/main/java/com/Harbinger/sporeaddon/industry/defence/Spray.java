package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.Spore.core.Sfluids;
import com.Harbinger.sporeaddon.antigen.AntigenConfig;
import com.Harbinger.sporeaddon.antigen.AntigenContent;
import com.Harbinger.sporeaddon.antigen.PurificationEffect;
import com.Harbinger.sporeaddon.protection.Protection;
import com.Harbinger.sporeaddon.util.InfectionCleaner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What one portion of fluid does in the cone in front of a nozzle. */
public enum Spray {
    ANTIGEN(new DustParticleOptions(new Vector3f(0.95F, 0.45F, 0.3F), 1.3F)),
    ANTISEPTIC(new DustParticleOptions(new Vector3f(0.85F, 0.95F, 0.93F), 1.2F)),
    BILE(new DustParticleOptions(new Vector3f(0.55F, 0.5F, 0.12F), 1.2F)),
    WATER(ParticleTypes.SPLASH);

    private static final double NOZZLE_WIDTH = 0.75, SPREAD = 0.35;

    private final ParticleOptions particle;

    Spray(ParticleOptions particle) { this.particle = particle; }

    @Nullable
    public static Spray of(FluidStack stack) {
        if (stack.isEmpty()) return null;
        Fluid fluid = stack.getFluid();
        if (fluid.isSame(AntigenContent.SOLUTION.get())) return ANTIGEN;
        if (fluid.isSame(DefenceContent.ANTISEPTIC.get())) return ANTISEPTIC;
        if (fluid.getFluidType() == Sfluids.BILE_FLUID_TYPE) return BILE;
        return fluid.is(FluidTags.WATER) ? WATER : null;
    }

    /**
     * @param nozzle    a point just in front of the sprayer
     * @param direction where it points, of length 1
     * @param blocks    how many blocks may be cleaned at most
     * @return how many blocks were cleaned or mobs hurt
     */
    public int release(ServerLevel level, Vec3 nozzle, Vec3 direction, int blocks) {
        int range = this == ANTIGEN ? DefenceConfig.SPRAYER_RANGE.get() * 3 / 2 : DefenceConfig.SPRAYER_RANGE.get();
        AABB area = new AABB(nozzle, nozzle.add(direction.scale(range))).inflate(NOZZLE_WIDTH + SPREAD * range);
        for (int i = 1; i <= 3; i++) {
            Vec3 at = nozzle.add(direction.scale(i * range / 4.0));
            if (!isClear(level, nozzle, at)) break;
            double wide = SPREAD * i * range / 8.0;
            level.sendParticles(particle, at.x, at.y, at.z, 4 * i, wide, wide, wide, 0);
        }
        level.playSound(null, BlockPos.containing(nozzle), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.15F, 1.6F);
        return switch (this) {
            case ANTIGEN -> clean(level, nozzle, direction, area, range, blocks * AntigenConfig.SPRAY_FACTOR.get()) + treat(level, nozzle, direction, area, range);
            case ANTISEPTIC -> clean(level, nozzle, direction, area, range, blocks);
            case WATER -> level.random.nextDouble() < DefenceConfig.WATER_CHANCE.get() ? clean(level, nozzle, direction, area, range, 1) : 0;
            case BILE -> burn(level, nozzle, direction, area, range);
        };
    }

    private int clean(ServerLevel level, Vec3 nozzle, Vec3 direction, AABB area, int range, int limit) {
        int cleaned = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.getMinPosition()), BlockPos.containing(area.getMaxPosition()))) {
            if (!inCone(nozzle, direction, Vec3.atCenterOf(pos), range) || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            // Machines may be overgrown without being an infected block themselves
            if (state.isAir() || !Protection.isInfection(state) && !state.hasBlockEntity() || !isExposed(level, nozzle, pos)) continue;
            BlockPos target = pos.immutable();
            if (this == ANTIGEN) InfectionCleaner.eradicate(level, target, state);
            else if (this == WATER) InfectionCleaner.cleanGradually(level, target, level.random);
            else InfectionCleaner.cleanFully(level, target, false);
            // With water a try counts as well, it is meant to be slow
            if ((this == WATER || level.getBlockState(target) != state) && ++cleaned >= limit) break;
        }
        return cleaned;
    }

    private static int treat(ServerLevel level, Vec3 nozzle, Vec3 direction, AABB area, int range) {
        int treated = 0;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            Vec3 body = entity.getBoundingBox().getCenter();
            if (inCone(nozzle, direction, body, range + entity.getBbWidth() / 2) && isClear(level, nozzle, body)
                    && PurificationEffect.treat(level, entity)) treated++;
        }
        return treated;
    }

    private int burn(ServerLevel level, Vec3 nozzle, Vec3 direction, AABB area, int range) {
        int hurt = 0;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            Vec3 body = entity.getBoundingBox().getCenter();
            if (inCone(nozzle, direction, body, range + entity.getBbWidth() / 2) && isClear(level, nozzle, body)
                    && entity.hurt(level.damageSources().magic(), DefenceConfig.BILE_DAMAGE.get().floatValue())) hurt++;
        }
        return hurt;
    }

    private static boolean inCone(Vec3 nozzle, Vec3 direction, Vec3 point, double range) {
        Vec3 way = point.subtract(nozzle);
        double along = way.dot(direction);
        if (along < -0.6 || along > range) return false;
        return way.subtract(direction.scale(along)).lengthSqr() <= Math.pow(NOZZLE_WIDTH + SPREAD * Math.max(0, along), 2);
    }

    /** Whether the spray reaches the block itself or a free side of it that is turned to the nozzle. */
    private static boolean isExposed(ServerLevel level, Vec3 nozzle, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos), way = nozzle.subtract(center);
        if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return isClear(level, nozzle, center);
        for (Direction side : Direction.values()) {
            // The nozzle has to be in front of this side
            if (way.x * side.getStepX() + way.y * side.getStepY() + way.z * side.getStepZ() <= 0.5) continue;
            if (isClear(level, nozzle, center.relative(side, 0.55))) return true;
        }
        return false;
    }

    private static boolean isClear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }
}
