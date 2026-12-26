package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Spore lets some infected planks and stairs fall down, which takes the block away before setting an infected one. */
@Mixin(FallingBlockEntity.class)
abstract class FallingBlockEntityMixin {
    @Inject(method = "fall", at = @At("HEAD"), cancellable = true)
    private static void sporeaddon$keepInfectionOut(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<FallingBlockEntity> info) {
        // The entity is never added to the world, callers only expect to get one
        if (Protection.forbids(level, pos, state)) info.setReturnValue(new FallingBlockEntity(EntityType.FALLING_BLOCK, level));
    }
}
