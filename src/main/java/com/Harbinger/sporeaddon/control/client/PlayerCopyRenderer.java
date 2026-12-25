package com.Harbinger.sporeaddon.control.client;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.control.AlphaDoppelganger;
import com.Harbinger.sporeaddon.control.PlayerCopyMob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws a {@link PlayerCopyMob} with the copied player's skin, armor and items, covered in growths.
 * Models of mutations (arm, wings, spikes) belong into further layers that read {@link PlayerCopyMob#mutations()}.
 */
public class PlayerCopyRenderer<T extends PlayerCopyMob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
    private static final ResourceLocation GROWTH =
            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/doppelganger_growth.png");
    private static final float SCALE = 1.08F;

    private final PlayerModel<T> wide;
    private final PlayerModel<T> slim;

    public PlayerCopyRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        wide = model;
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        addLayer(new GrowthLayer<>(this));
    }

    private static PlayerSkin skin(PlayerCopyMob mob) {
        return mob.profile() == null ? DefaultPlayerSkin.get(mob.getUUID())
                : Minecraft.getInstance().getSkinManager().getInsecureSkin(mob.profile());
    }

    @Override
    public void render(T mob, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        model = skin(mob).model() == PlayerSkin.Model.SLIM ? slim : wide;
        super.render(mob, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) { return skin(mob).texture(); }

    @Override
    protected void scale(T mob, PoseStack pose, float partialTick) { pose.scale(SCALE, SCALE, SCALE); }

    @Override
    protected boolean isShaking(T mob) { return super.isShaking(mob) || mob instanceof AlphaDoppelganger alpha && alpha.isRooted(); }

    private static class GrowthLayer<T extends PlayerCopyMob> extends RenderLayer<T, PlayerModel<T>> {
        GrowthLayer(RenderLayerParent<T, PlayerModel<T>> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, T mob, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            if (!mob.isInvisible()) renderColoredCutoutModel(getParentModel(), GROWTH, pose, buffer, light, mob, -1);
        }
    }
}
