package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Spore infects blocks from dozens of places without any event, but all of them end up here. */
@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void sporeaddon$keepInfectionOut(BlockPos pos, BlockState state, int flags, int recursion, CallbackInfoReturnable<Boolean> info) {
        if (Protection.forbids((Level) (Object) this, pos, state)) info.setReturnValue(false);
    }
}
