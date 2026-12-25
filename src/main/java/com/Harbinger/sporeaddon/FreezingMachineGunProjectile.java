package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.util.SnowBurst;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.ProjectileContext;
import rbasamoyai.createbigcannons.munitions.autocannon.bullet.MachineGunProjectile;

public class FreezingMachineGunProjectile extends MachineGunProjectile {

    public FreezingMachineGunProjectile(EntityType<? extends MachineGunProjectile> type, Level level) {
        super(type, level);
    }

    private boolean burst = false;

    @Override
    protected boolean onHitEntity(Entity entity, ProjectileContext ctx) {
        // The snow has to reach the mob before the bullet kills it, a dead mob cannot be cured
        if (SporeMobs.isSpore(entity)) snowBurst(entity.getBoundingBox().getCenter());
        return super.onHitEntity(entity, ctx);
    }

    @Override
    protected boolean onImpactFluid(ProjectileContext ctx, BlockState state, FluidState fluidState, Vec3 startPos, BlockHitResult hitResult) {
        snowBurst(hitResult.getLocation());
        return super.onImpactFluid(ctx, state, fluidState, startPos, hitResult);
    }

    @Override
    protected ImpactResult calculateBlockPenetration(ProjectileContext ctx, BlockState state, BlockHitResult hitResult) {
        // Always bursts on the surface and never damages the block
        ImpactResult impact = new ImpactResult(ImpactResult.KinematicOutcome.STOP, true);
        this.onImpact(hitResult, impact, ctx);
        return impact;
    }

    @Override
    protected boolean onImpact(HitResult result, ImpactResult impactResult, ProjectileContext ctx) {
        snowBurst(result.getLocation());
        return super.onImpact(result, impactResult, ctx);
    }

    /** One hit is reported through several of the callbacks above, but a round bursts only once. */
    private void snowBurst(Vec3 center) {
        if (burst || !(this.level() instanceof ServerLevel level)) return;
        burst = true;
        SnowBurst.explode(level, center, AddonConfig.SNOW_BURST_RADIUS.get());
    }
}
