package com.Harbinger.sporeaddon.industry.defence.client;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.antigen.AntigenContent;
import com.Harbinger.sporeaddon.industry.defence.DefenceContent;
import com.Harbinger.sporeaddon.industry.defence.SporeFilterBlock;
import com.Harbinger.sporeaddon.industry.defence.SporeFilterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = SporeAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DefenceClient {
    private DefenceClient() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(DefenceContent.SPORE_FILTER_BE.get(), FilterRenderer::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(DefenceContent.ANTISEPTIC.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(DefenceContent.FLOWING_ANTISEPTIC.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AntigenContent.SOLUTION.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AntigenContent.FLOWING_SOLUTION.get(), RenderType.translucent());
        });
    }

    /** Water with a milky tint, and with a tint of raw flesh. */
    @SubscribeEvent
    public static void fluids(RegisterClientExtensionsEvent event) {
        event.registerFluidType(tinted(0xE6E4F2EC), DefenceContent.ANTISEPTIC_TYPE.get());
        event.registerFluidType(tinted(0xE6E86A4E), AntigenContent.SOLUTION_TYPE.get());
    }

    private static IClientFluidTypeExtensions tinted(int color) {
        return new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() { return ResourceLocation.withDefaultNamespace("block/water_still"); }

            @Override
            public ResourceLocation getFlowingTexture() { return ResourceLocation.withDefaultNamespace("block/water_flow"); }

            @Override
            public ResourceLocation getOverlayTexture() { return ResourceLocation.withDefaultNamespace("block/water_overlay"); }

            @Override
            public int getTintColor() { return color; }
        };
    }

    /** Only the half of the shaft that sticks out at the back. */
    private static class FilterRenderer extends KineticBlockEntityRenderer<SporeFilterBlockEntity> {
        FilterRenderer(BlockEntityRendererProvider.Context context) { super(context); }

        /** Create's renderer leaves the shaft to Flywheel where it runs, and there is no Flywheel visual here. */
        @Override
        protected void renderSafe(SporeFilterBlockEntity filter, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            BlockState state = getRenderedBlockState(filter);
            renderRotatingBuffer(filter, getRotatedModel(filter, state), pose, buffers.getBuffer(RenderType.solid()), light);
        }

        @Override
        protected SuperByteBuffer getRotatedModel(SporeFilterBlockEntity filter, BlockState state) {
            return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, state.getValue(SporeFilterBlock.FACING).getOpposite());
        }
    }
}
