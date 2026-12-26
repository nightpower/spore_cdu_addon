package com.Harbinger.sporeaddon.industry.reactor;

import com.Harbinger.sporeaddon.SporeAddon;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Draws the turning shafts, with Flywheel where it runs and without it elsewhere. */
@EventBusSubscriber(modid = SporeAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class ReactorClient {
    private ReactorClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ReactorContent.BIOREACTOR_BE.get(), ShaftRenderer::new);
        event.registerBlockEntityRenderer(ReactorContent.FLESH_ENGINE_BE.get(), HalfShaftRenderer::new);
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            SimpleBlockEntityVisualizer.builder(ReactorContent.BIOREACTOR_BE.get()).factory(SingleAxisRotatingVisual::shaft).apply();
            SimpleBlockEntityVisualizer.builder(ReactorContent.FLESH_ENGINE_BE.get()).factory(OrientedRotatingVisual.of(AllPartialModels.SHAFT_HALF)).apply();
        });
    }

    private static final class HalfShaftRenderer extends KineticBlockEntityRenderer<FleshEngineBlockEntity> {
        private HalfShaftRenderer(BlockEntityRendererProvider.Context context) { super(context); }

        @Override
        protected SuperByteBuffer getRotatedModel(FleshEngineBlockEntity engine, BlockState state) {
            return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state);
        }
    }
}
