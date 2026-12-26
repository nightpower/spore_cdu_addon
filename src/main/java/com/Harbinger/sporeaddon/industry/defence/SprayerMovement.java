package com.Harbinger.sporeaddon.industry.defence;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A sprayer on a train or another contraption cleans the ground it passes, with fluid from the tanks on board. */
public class SprayerMovement implements MovementBehaviour {
    /** It passes every place only once, so it works harder than one that stands still. */
    private static final int BLOCKS_FACTOR = 8;

    private static Vec3 facing(MovementContext context) {
        return Vec3.atLowerCornerOf(context.state.getValue(SprayerBlock.FACING).getNormal());
    }

    @Override
    public Vec3 getActiveAreaOffset(MovementContext context) { return facing(context); }

    @Override
    public void visitNewPosition(MovementContext context, BlockPos pos) {
        if (!(context.world instanceof ServerLevel level) || context.position == null || !isActive(context)) return;
        IFluidHandler tanks = context.contraption.getStorage().getFluids();
        if (tanks == null) return;
        Spray spray = drain(tanks, com.Harbinger.sporeaddon.antigen.AntigenContent.SOLUTION.get()) ? Spray.ANTIGEN
                : drain(tanks, DefenceContent.ANTISEPTIC.get()) ? Spray.ANTISEPTIC : drain(tanks, Fluids.WATER) ? Spray.WATER : null;
        if (spray == null) return;
        Vec3 direction = context.rotation.apply(facing(context)).normalize();
        // The position is that of the active area, which is one block ahead
        spray.release(level, context.position.subtract(direction.scale(0.4)), direction, DefenceConfig.SPRAYER_BLOCKS.get() * BLOCKS_FACTOR);
    }

    private static boolean drain(IFluidHandler tanks, Fluid fluid) {
        FluidStack portion = new FluidStack(fluid, DefenceConfig.SPRAYER_USE.get());
        if (tanks.drain(portion, IFluidHandler.FluidAction.SIMULATE).getAmount() < portion.getAmount()) return false;
        tanks.drain(portion, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }
}
