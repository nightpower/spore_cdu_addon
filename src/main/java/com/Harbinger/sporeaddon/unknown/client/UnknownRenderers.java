package com.Harbinger.sporeaddon.unknown.client;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.unknown.FleshChunk;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.unknown.UnknownCreature;
import com.Harbinger.sporeaddon.unknown.WormBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.ArrayList;
import java.util.List;

/** Looks of the unknown creature, of the chunk of flesh and of the worm. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class UnknownRenderers {
    private static final ResourceLocation TEXTURE = id("textures/entity/unknown_flesh.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/unknown_flesh_eyes.png"));

    private UnknownRenderers() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, path); }

    private static ModelLayerLocation layer(int shape) { return new ModelLayerLocation(id("unknown_creature_" + shape), "main"); }

    private static final ModelLayerLocation CHUNK_LAYER = new ModelLayerLocation(id("flesh_chunk"), "main");

    private static final ModelLayerLocation WORM_LAYER = new ModelLayerLocation(id("flesh_worm"), "main");
    private static final ModelLayerLocation BOSS_LAYER = new ModelLayerLocation(id("worm_boss"), "main");
    private static final ModelLayerLocation TENTACLE_LAYER = new ModelLayerLocation(id("flesh_worm"), "tentacle");

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.UNKNOWN_CREATURE.get(), CreatureRenderer::new);
        event.registerEntityRenderer(AddonEntities.FLESH_CHUNK.get(), ChunkRenderer::new);
        event.registerEntityRenderer(AddonEntities.FLESH_WORM.get(), context -> new WormRenderer(context, WORM_LAYER, 1));
        event.registerEntityRenderer(AddonEntities.WORM_BOSS.get(), context -> new WormRenderer(context, BOSS_LAYER, WormBoss.SIZE / 2));
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (int i = 0; i < UnknownCreature.SHAPES; i++) {
            int shape = i;
            event.registerLayerDefinition(layer(shape), () -> FleshShapes.creature(shape));
        }
        event.registerLayerDefinition(CHUNK_LAYER, FleshShapes::chunk);
        event.registerLayerDefinition(WORM_LAYER, FleshShapes::worm);
        event.registerLayerDefinition(BOSS_LAYER, FleshShapes::boss);
        event.registerLayerDefinition(TENTACLE_LAYER, FleshShapes::tentacle);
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

    private static class WormRenderer extends MobRenderer<FleshWorm, WormModel> {
        /** Length of a link of the tentacle model in blocks. */
        private static final float LINK = 4 / 16F;
        private static final int LINKS = 24;
        private final ModelPart link, tip;
        private final float modelScale;

        WormRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float modelScale) {
            super(context, new WormModel(context.bakeLayer(layer)), 0.6F * modelScale);
            this.modelScale = modelScale;
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() { return EYES; }
            });
            ModelPart tentacle = context.bakeLayer(TENTACLE_LAYER);
            link = tentacle.getChild("link");
            tip = tentacle.getChild("tip");
        }

        @Override
        public void render(FleshWorm worm, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            if (worm.isHidden()) return;
            super.render(worm, yaw, partialTick, pose, buffers, light);
            float out = FleshWorm.reachOut(worm.strikeTime(partialTick));
            if (out <= 0) return;
            Vec3 from = worm.throat(Mth.rotLerp(partialTick, worm.yBodyRotO, worm.yBodyRot));
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            float age = worm.tickCount + partialTick;
            for (Vec3 aim : worm.aims()) drawTentacle(worm, from, aim.subtract(from), out, age, pose, buffer, light);
        }

        @Override
        protected void scale(FleshWorm worm, PoseStack pose, float partialTick) { pose.scale(modelScale, modelScale, modelScale); }

        @Override
        protected float getShadowRadius(FleshWorm worm) { return worm.isHidden() ? 0 : super.getShadowRadius(worm); }

        /** Goes into the ground head first and comes out of it head first. */
        @Override
        protected void setupRotations(FleshWorm worm, PoseStack pose, float bob, float bodyYaw, float partialTick, float scale) {
            super.setupRotations(worm, pose, bob, bodyYaw, partialTick, scale);
            float sunk = worm.sunk(partialTick);
            if (sunk <= 0) return;
            // Already inside the scale of the entity
            float depth = worm.size() / worm.getScale() * (worm.isDiggingIn() ? 3 : 1.6F);
            pose.translate(0, -depth * sunk, 0);
            pose.mulPose(Axis.XP.rotationDegrees((worm.isDiggingIn() ? -65 : 80) * Mth.sqrt(sunk)));
        }

        private void drawTentacle(FleshWorm worm, Vec3 from, Vec3 way, float out, float age, PoseStack pose, VertexConsumer buffer, int light) {
            Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 at = from;
            for (int i = 1; i <= LINKS; i++) {
                Vec3 next = point(from, way, side, out, (float) i / LINKS, age);
                boolean last = i == LINKS;
                float thickness = worm.size() * (0.5F + 1.1F * (1 - (float) i / LINKS));
                drawAlong(link, at, next, thickness, (float) at.distanceTo(next) / LINK * 1.1F, pose, buffer, light);
                if (last) drawAlong(tip, next, next.add(next.subtract(at)), worm.size() * 0.8F, worm.size() * 0.8F, pose, buffer, light);
                at = next;
            }
        }

        /** It winds on its way and is straight when it hits. */
        private static Vec3 point(Vec3 from, Vec3 way, Vec3 side, float out, float part, float age) {
            float bend = Mth.sin(part * Mth.PI) * (0.08F + 0.35F * (1 - out));
            return from.add(way.scale(out * part)).add(side.scale(Mth.sin(part * 8 - age * 0.9F) * bend)).add(0, Mth.cos(part * 6 - age * 0.7F) * bend * 0.6F, 0);
        }

        private static void drawAlong(ModelPart part, Vec3 from, Vec3 to, float thickness, float length, PoseStack pose, VertexConsumer buffer, int light) {
            Vec3 way = to.subtract(from);
            pose.pushPose();
            pose.translate(from.x, from.y, from.z);
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z)));
            pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(way.y, way.horizontalDistance())));
            pose.scale(thickness, thickness, length);
            part.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(FleshWorm worm) { return TEXTURE; }
    }

    private static class WormModel extends HierarchicalModel<FleshWorm> {
        private static final float JAW_CLOSED = 0.42F, JAW_OPEN = -0.95F;
        private final ModelPart root;
        private final List<ModelPart> segments = new ArrayList<>(), jaws = new ArrayList<>();
        private float partialTick;

        WormModel(ModelPart root) {
            this.root = root;
            for (ModelPart part = root; part.hasChild("segment" + segments.size()); ) {
                part = part.getChild("segment" + segments.size());
                segments.add(part);
            }
            while (segments.get(0).hasChild("side" + jaws.size())) jaws.add(segments.get(0).getChild("side" + jaws.size()).getChild("jaw"));
        }

        @Override
        public ModelPart root() { return root; }

        @Override
        public void prepareMobModel(FleshWorm worm, float walk, float walkAmount, float partialTick) { this.partialTick = partialTick; }

        @Override
        public void setupAnim(FleshWorm worm, float walk, float walkAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float before = 0;
            for (int i = 1; i < segments.size(); i++) {
                ModelPart segment = segments.get(i);
                float turned = worm.turnedSince(i * 3) * Mth.DEG_TO_RAD;
                segment.yRot += Mth.clamp(turned - before, -0.6F, 0.6F) + Mth.sin(age * 0.12F - i * 0.9F) * (0.06F + 0.22F * walkAmount);
                before = turned;
                float swell = 1 + Mth.sin(age * 0.2F - i * 1.1F) * 0.05F;
                segment.xScale = swell;
            }
            float strike = worm.strikeTime(partialTick);
            float open = strike <= 0 ? 0 : strike < FleshWorm.OPEN ? strike / FleshWorm.OPEN : Mth.clamp((FleshWorm.END - strike) / 4, 0, 1);
            segments.get(0).xRot += headPitch * Mth.DEG_TO_RAD * 0.5F;
            // Draws back before it strikes
            segments.get(0).z += strike > 0 && strike < FleshWorm.OPEN ? open * 2 : 0;
            for (int i = 0; i < jaws.size(); i++) {
                jaws.get(i).xRot = Mth.lerp(open, JAW_CLOSED + Mth.sin(age * 0.1F + i) * 0.07F, JAW_OPEN + Mth.sin(age * 0.8F + i) * 0.06F);
            }
        }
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
