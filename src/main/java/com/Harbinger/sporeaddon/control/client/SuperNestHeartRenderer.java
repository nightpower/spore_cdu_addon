package com.Harbinger.sporeaddon.control.client;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.control.SuperNestHeart;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Placeholder model: a beating lump of flesh with vessels. */
public class SuperNestHeartRenderer extends MobRenderer<SuperNestHeart, SuperNestHeartRenderer.Model> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "super_nest_heart"), "main");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/super_nest_heart.png");
    private static final float BEAT_SPEED = 0.314F;

    public SuperNestHeartRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 1.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(SuperNestHeart heart) { return TEXTURE; }

    @Override
    protected void scale(SuperNestHeart heart, PoseStack pose, float partialTick) {
        float beat = Math.max(0, Mth.sin((heart.tickCount + partialTick) * BEAT_SPEED));
        float scale = 1.4F + beat * beat * 0.12F;
        pose.scale(scale, scale, scale);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-14, -26, -11, 28, 24, 22), PartPose.offset(0, 24, 0));
        root.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 48).addBox(-9, -4, -8, 18, 6, 16), PartPose.offset(0, 22, 0));
        root.addOrReplaceChild("lobe", CubeListBuilder.create().texOffs(0, 72).addBox(-2, -8, -7, 14, 14, 14), PartPose.offsetAndRotation(10, 10, 0, 0, 0.3F, 0.3F));
        root.addOrReplaceChild("aorta", CubeListBuilder.create().texOffs(60, 72).addBox(-4, -14, -4, 8, 14, 8), PartPose.offsetAndRotation(-4, 0, 0, 0, 0, -0.25F));
        root.addOrReplaceChild("vein", CubeListBuilder.create().texOffs(94, 72).addBox(-2.5F, -11, -2.5F, 5, 12, 5), PartPose.offsetAndRotation(6, 0, 3, -0.2F, 0, 0.35F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static class Model extends HierarchicalModel<SuperNestHeart> {
        private final ModelPart root;

        Model(ModelPart root) { this.root = root; }

        @Override
        public ModelPart root() { return root; }

        @Override
        public void setupAnim(SuperNestHeart heart, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {}
    }
}
