package com.Harbinger.sporeaddon.industry.living;

import com.Harbinger.sporeaddon.SporeAddon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
final class LivingClient {
    private LivingClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LivingContent.SPINE_SHAFT_BE.get(), SpineRenderer::new);
    }

    /** Turns the block's own model. Create's renderer leaves this to Flywheel where it runs, and there is no Flywheel visual here. */
    private static final class SpineRenderer extends KineticBlockEntityRenderer<SimpleKineticBlockEntity> {
        private SpineRenderer(BlockEntityRendererProvider.Context context) { super(context); }

        @Override
        protected void renderSafe(SimpleKineticBlockEntity spine, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            BlockState state = getRenderedBlockState(spine);
            renderRotatingBuffer(spine, getRotatedModel(spine, state), pose, buffers.getBuffer(getRenderType(spine, state)), light);
        }
    }
}
