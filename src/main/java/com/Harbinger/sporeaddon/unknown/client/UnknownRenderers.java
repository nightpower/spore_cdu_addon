package com.Harbinger.sporeaddon.unknown.client;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.unknown.FleshChunk;
import com.Harbinger.sporeaddon.unknown.UnknownCreature;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.ArrayList;
import java.util.List;

/** Looks of the unknown creature and of the chunk of flesh. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class UnknownRenderers {
    private static final ResourceLocation TEXTURE = id("textures/entity/unknown_flesh.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/unknown_flesh_eyes.png"));

    private UnknownRenderers() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, path); }

    private static ModelLayerLocation layer(int shape) { return new ModelLayerLocation(id("unknown_creature_" + shape), "main"); }

    private static final ModelLayerLocation CHUNK_LAYER = new ModelLayerLocation(id("flesh_chunk"), "main");

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.UNKNOWN_CREATURE.get(), CreatureRenderer::new);
        event.registerEntityRenderer(AddonEntities.FLESH_CHUNK.get(), ChunkRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (int i = 0; i < UnknownCreature.SHAPES; i++) {
            int shape = i;
            event.registerLayerDefinition(layer(shape), () -> FleshShapes.creature(shape));
        }
        event.registerLayerDefinition(CHUNK_LAYER, FleshShapes::chunk);
    }

    private static class CreatureRenderer extends MobRenderer<UnknownCreature, Flesh<UnknownCreature>> {
        private final List<Flesh<UnknownCreature>> shapes = new ArrayList<>();

        CreatureRenderer(EntityRendererProvider.Context context) {
            super(context, new Flesh<>(context.bakeLayer(layer(0))), 0.6F);
            shapes.add(model);
            for (int i = 1; i < UnknownCreature.SHAPES; i++) shapes.add(new Flesh<>(context.bakeLayer(layer(i))));
            addLayer(new Eyes<>(this));
        }

        @Override
        public void render(UnknownCreature mob, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            model = shapes.get(mob.shape());
            super.render(mob, yaw, partialTick, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(UnknownCreature mob) { return TEXTURE; }
    }

    private static class ChunkRenderer extends MobRenderer<FleshChunk, Flesh<FleshChunk>> {
        ChunkRenderer(EntityRendererProvider.Context context) {
            super(context, new Flesh<>(context.bakeLayer(CHUNK_LAYER)), 0.6F);
            addLayer(new Eyes<>(this));
        }

        @Override
        protected void scale(FleshChunk chunk, PoseStack pose, float partialTick) {
            float growth = chunk.growth();
            float beat = Math.max(0, Mth.sin((chunk.tickCount + partialTick) * (0.12F + 0.2F * growth)));
            float size = 0.7F + 0.8F * growth;
            pose.scale(size * (1 + beat * 0.05F), size * (1 + beat * 0.12F), size * (1 + beat * 0.05F));
        }

        @Override
        public ResourceLocation getTextureLocation(FleshChunk chunk) { return TEXTURE; }
    }

    private static class Eyes<T extends Mob> extends EyesLayer<T, Flesh<T>> {
        Eyes(RenderLayerParent<T, Flesh<T>> parent) { super(parent); }

        @Override
        public RenderType renderType() { return EYES; }
    }

    /** Animates whatever pieces the body happens to have. */
    private static class Flesh<T extends Mob> extends HierarchicalModel<T> {
        private final ModelPart root;
        private final List<ModelPart> legs, lumps, arms, heads;

        Flesh(ModelPart root) {
            this.root = root;
            legs = numbered(root, "leg");
            ModelPart body = root.getChild("body");
            lumps = numbered(body, "lump");
            arms = numbered(body, "arm");
            heads = numbered(body, "head");
        }

        private static List<ModelPart> numbered(ModelPart parent, String name) {
            List<ModelPart> parts = new ArrayList<>();
            while (parent.hasChild(name + parts.size())) parts.add(parent.getChild(name + parts.size()));
            return parts;
        }

        @Override
        public ModelPart root() { return root; }

        @Override
        public void setupAnim(T mob, float walk, float walkAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            for (int i = 0; i < legs.size(); i++) legs.get(i).xRot += Mth.cos(walk * 0.7F + i * 2.4F) * walkAmount;
            // It limps, because its legs do not match
            root.getChild("body").zRot += Mth.cos(walk * 0.35F) * 0.15F * walkAmount;
            root.getChild("body").y += Mth.sin(age * 0.08F) * 0.4F;
            for (int i = 0; i < lumps.size(); i++) {
                float swell = 1 + Mth.sin(age * 0.11F + i * 1.7F) * 0.05F;
                lumps.get(i).xScale = lumps.get(i).yScale = lumps.get(i).zScale = swell;
            }
            float hit = Mth.sin(attackTime * Mth.PI);
            for (int i = 0; i < arms.size(); i++) {
                ModelPart arm = arms.get(i);
                arm.xRot += Mth.sin(age * 0.09F + i * 2) * 0.12F + Mth.cos(walk * 0.7F + i * Mth.PI) * 0.6F * walkAmount - hit * 1.4F;
                arm.getChild("hand").xRot += Mth.sin(age * 0.13F + i) * 0.15F + hit * 0.5F;
            }
            for (int i = 0; i < heads.size(); i++) {
                ModelPart head = heads.get(i);
                head.yRot += headYaw * Mth.DEG_TO_RAD * 0.7F;
                head.xRot += headPitch * Mth.DEG_TO_RAD * 0.7F;
                head.zRot += Mth.sin(age * 0.06F + i * 3) * 0.12F;
                head.getChild("jaw").xRot += Math.max(0, Mth.sin(age * 0.15F + i * 2)) * 0.2F + hit * 0.5F;
            }
        }
    }
}
