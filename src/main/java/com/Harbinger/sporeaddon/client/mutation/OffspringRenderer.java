package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.skill.OffspringEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** A torn off piece of flesh that drags itself along on tentacles, with a split mouth and a few mushrooms on the back. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public class OffspringRenderer extends MobRenderer<OffspringEntity, OffspringRenderer.Model> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/mutation/offspring.png");
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "offspring"), "main");
    private static final int LIMBS = 6;

    public OffspringRenderer(EntityRendererProvider.Context context) { super(context, new Model(context.bakeLayer(LAYER)), 0.35F); }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.OFFSPRING.get(), OffspringRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) { event.registerLayerDefinition(LAYER, OffspringRenderer::shape); }

    @Override
    public ResourceLocation getTextureLocation(OffspringEntity entity) { return TEXTURE; }

    @Override
    protected void scale(OffspringEntity entity, PoseStack pose, float partialTick) {
        float age = entity.tickCount + partialTick;
        // Swells up while it tears itself off
        float size = 0.35F + 0.65F * Mth.clamp(age / 10, 0, 1);
        float beat = Math.max(0, Mth.sin(age * 0.25F)) * 0.04F;
        pose.scale(size * (1 + beat), size * (1 - beat), size * (1 + beat));
    }

    /** The texture: flesh in the upper half, below it cap and bone, then tentacle and bile. All patches are 16 high and 32 wide, the flesh 64 by 32. */
    public static LayerDefinition shape() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -2.5F, -3F, 7F, 5F, 7F), PartPose.offset(0F, 20.5F, 0F));
        body.addOrReplaceChild("hump", CubeListBuilder.create()
                .texOffs(28, 2).addBox(-2.5F, -2.5F, -2F, 5F, 3F, 5F), PartPose.offsetAndRotation(0.4F, -2F, 0.8F, 0.15F, 0.3F, 0.1F));
        body.addOrReplaceChild("side", CubeListBuilder.create()
                .texOffs(6, 16).addBox(-1.5F, -1.5F, -2F, 3F, 3F, 5F), PartPose.offsetAndRotation(-3.2F, 0.3F, 0.5F, 0F, -0.25F, 0.3F));
        body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(24, 14).addBox(-2F, -1.5F, 0F, 4F, 3F, 4F), PartPose.offsetAndRotation(0.3F, 0.7F, 3.4F, -0.2F, 0.15F, 0F));

        // The mouth opens to the sides like a wound
        for (int side = -1; side <= 1; side += 2) {
            CubeListBuilder jaw = CubeListBuilder.create().texOffs(side < 0 ? 40 : 46, 16).addBox(side < 0 ? -1.5F : -0.5F, -2F, -3F, 2F, 4F, 3F);
            for (int i = 0; i < 3; i++) jaw.texOffs(34 + i * 6, 33).addBox(side < 0 ? 0.1F : -1.1F, -1.7F + i * 1.3F, -3.4F + (i == 1 ? 0.3F : 0F), 1F, 0.7F, 2F);
            body.addOrReplaceChild(side < 0 ? "jaw0" : "jaw1", jaw, PartPose.offset(side * 1.7F, 0.1F, -2.6F));
        }
        body.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(36, 48).addBox(-1.3F, -1.6F, -3.3F, 2.6F, 3.2F, 1F), PartPose.ZERO);

        // Mushrooms, bile bulbs and a broken rib on the back
        float[][] fungi = {{-1.2F, -4.1F, 2.2F, -0.3F, -0.25F}, {1.8F, -4.3F, 0.6F, 0.05F, 0.3F}, {-2.8F, -2.2F, 1.6F, -0.2F, -0.8F}};
        for (int i = 0; i < fungi.length; i++) {
            float[] at = fungi[i];
            float height = 2.2F - i * 0.5F;
            body.addOrReplaceChild("fungus" + i, CubeListBuilder.create()
                    .texOffs(0, 50).addBox(-0.5F, -height, -0.5F, 1F, height, 1F)
                    .texOffs(i * 2, 33).addBox(-1.5F, -height - 0.8F, -1.5F, 3F, 1F, 3F)
                    .texOffs(14 + i, 34).addBox(-1F, -height - 1.4F, -1F, 2F, 0.8F, 2F), PartPose.offsetAndRotation(at[0], at[1], at[2], at[3], 0F, at[4]));
        }
        body.addOrReplaceChild("bulb0", CubeListBuilder.create().texOffs(48, 52).addBox(-1F, -1F, -1F, 2F, 2F, 2F), PartPose.offset(2.6F, -2.3F, -1.7F));
        body.addOrReplaceChild("bulb1", CubeListBuilder.create().texOffs(50, 56).addBox(-0.7F, -0.7F, -0.7F, 1.4F, 1.4F, 1.4F), PartPose.offset(1.1F, -2.7F, -2.5F));
        body.addOrReplaceChild("rib", CubeListBuilder.create().texOffs(54, 34).addBox(-0.4F, -4F, -0.4F, 0.8F, 4F, 0.8F),
                PartPose.offsetAndRotation(3F, -1.2F, 2F, -0.7F, 0F, 0.7F));

        for (int i = 0; i < LIMBS; i++) {
            int side = i % 2 == 0 ? 1 : -1, row = i / 2;
            PartDefinition limb = root.addOrReplaceChild("limb" + i, CubeListBuilder.create()
                            .texOffs(4 + i, 50).addBox(-0.8F, -0.8F, 0F, 1.6F, 1.6F, 4F),
                    PartPose.offsetAndRotation(side * 2.9F, 21.5F, -2F + row * 2.4F, 0.35F, angle(i), 0F));
            limb.addOrReplaceChild("end", CubeListBuilder.create()
                    .texOffs(14 + i, 50).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 4.2F), PartPose.offsetAndRotation(0F, 0F, 3.7F, -0.75F, 0F, 0F));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The front ones reach forward, the last ones lie behind it. */
    private static float angle(int limb) { return (limb % 2 == 0 ? 1 : -1) * (2.35F - limb / 2 * 0.75F); }

    public static class Model extends HierarchicalModel<OffspringEntity> {
        private final ModelPart root, body;
        private final ModelPart[] limbs = new ModelPart[LIMBS];

        Model(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            for (int i = 0; i < LIMBS; i++) limbs[i] = root.getChild("limb" + i);
        }

        @Override
        public ModelPart root() { return root; }

        @Override
        public void setupAnim(OffspringEntity entity, float walk, float walkAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float amount = Math.min(1, walkAmount);
            for (int i = 0; i < LIMBS; i++) {
                // Opposite limbs pull in turns
                float phase = walk * 1.4F + (i % 2 == 0 ? 0 : Mth.PI) + i / 2 * 0.9F;
                limbs[i].yRot += Mth.cos(phase) * 0.5F * amount + Mth.sin(age * 0.07F + i * 2) * 0.1F;
                limbs[i].xRot -= Math.max(0, Mth.sin(phase)) * 0.45F * amount;
                limbs[i].getChild("end").xRot += Mth.sin(age * 0.1F + i * 1.7F) * 0.15F;
            }
            body.y += Mth.sin(age * 0.12F) * 0.2F - Math.abs(Mth.cos(walk * 1.4F)) * 0.6F * amount;
            body.zRot = Mth.sin(walk * 1.4F) * 0.08F * amount;
            float bite = Mth.sin(attackTime * Mth.PI);
            float open = 0.18F + Math.max(0, Mth.sin(age * 0.13F)) * 0.12F + bite * 0.7F;
            body.getChild("jaw0").yRot = open;
            body.getChild("jaw1").yRot = -open;
            body.xRot = -bite * 0.25F;
        }
    }
}
