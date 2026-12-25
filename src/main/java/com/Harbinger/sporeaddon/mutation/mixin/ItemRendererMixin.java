package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.client.mutation.InfectionVeins;
import com.Harbinger.sporeaddon.devourer.Infection;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    /** Only looks, so a mod that rewrites this method costs the veins and not the game. */
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"), require = 0)
    private void sporeaddon$veins(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose, MultiBufferSource buffers,
                                  int light, int overlay, BakedModel original, CallbackInfo info, @Local(argsOnly = true) BakedModel model) {
        if (Infection.isInfected(stack)) InfectionVeins.render((ItemRenderer) (Object) this, stack, model, pose, buffers, light);
    }
}
