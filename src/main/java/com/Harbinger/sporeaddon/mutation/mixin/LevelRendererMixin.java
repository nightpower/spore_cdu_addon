package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.client.mutation.Echolocation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    // Only the colour of the outline: not worth a crash if another renderer mod removes the call
    @WrapOperation(method = "renderLevel", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"))
    private int sporeaddon$heatColour(Entity entity, Operation<Integer> original) {
        return Echolocation.reveals(entity) ? Echolocation.colour(entity) : original.call(entity);
    }
}
