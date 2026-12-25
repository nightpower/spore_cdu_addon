package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import org.joml.Matrix4f;

/**
 * Flesh veins on an infected weapon. Works like the enchantment glint: the model is drawn once more over itself,
 * with a texture that repeats every 16 pixels of the item atlas, so it lies pixel by pixel on any weapon.
 */
@EventBusSubscriber(modid = SporeAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class InfectionVeins extends RenderStateShard {
    private static final RenderType TYPE = RenderType.create("sporeaddon_infection_veins", DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_GLINT_DIRECT_SHADER)
                    .setTextureState(new TextureStateShard(
                            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/mutation/infection_veins.png"), false, false))
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setDepthTestState(EQUAL_DEPTH_TEST)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setTexturingState(new TexturingStateShard("sporeaddon_atlas_pixels", InfectionVeins::fitAtlas, RenderSystem::resetTextureMatrix))
                    .createCompositeState(false));

    private InfectionVeins() { super("", () -> {}, () -> {}); }

    private static void fitAtlas() {
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(MissingTextureAtlasSprite.getLocation());
        RenderSystem.setTextureMatrix(new Matrix4f().scale(1 / (sprite.getU1() - sprite.getU0()), 1 / (sprite.getV1() - sprite.getV0()), 1));
    }

    @SubscribeEvent
    public static void register(RegisterRenderBuffersEvent event) { event.registerRenderBuffer(TYPE); }

    /** The pose is the one the item itself was drawn with. */
    public static void render(ItemRenderer renderer, ItemStack stack, BakedModel model, PoseStack pose, MultiBufferSource buffers, int light) {
        if (model.isCustomRenderer()) return;
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            renderer.renderModelLists(pass, stack, light, OverlayTexture.NO_OVERLAY, pose, buffers.getBuffer(TYPE));
        }
    }
}
