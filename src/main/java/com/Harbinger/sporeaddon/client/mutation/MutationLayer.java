package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;

/** Everything that has grown on a player: veins, chitin, spines, wings and the mutated arm. */
public final class MutationLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Turn of the blade in the wrist: it points forward with the teeth down and stays out of the ground. */
    private static final Vector3f BLADE_POSE = new Vector3f(-70, 0, 0).mul(Mth.DEG_TO_RAD);
    /** A sneaking player holds the arm lower and further forward. */
    private static final Vector3f BLADE_POSE_SNEAKING = new Vector3f(-95, 0, 0).mul(Mth.DEG_TO_RAD);
    /** The same in first person: the teeth look at the ground, a little turned so that the flat of the blade is seen. */
    private static final Vector3f BLADE_POSE_FIRST_PERSON = new Vector3f(-85.2F, 44.2F, -118.9F).mul(Mth.DEG_TO_RAD);
    private static final int SPINES = 6;

    public MutationLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        MutationModels models = MutationModels.baked;
        SymbiosisData data = Symbiosis.get(player);
        if (models == null || !data.symbiote() || player.isInvisible() || player.isSpectator()) return;
        PlayerModel<AbstractClientPlayer> body = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);

        float veins = Math.min(1, data.overload() / SymbiosisData.MAX_OVERLOAD * 0.75F + data.mutations().size() * 0.03F);
        if (veins > 0.02F) {
            body.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(MutationModels.VEINS_TEXTURE)), light, overlay,
                    FastColor.ARGB32.color(Math.round(veins * 255), 0xFFFFFF));
        }
        float fury = Math.min(1, DevourerClient.bonus(player));
        if (fury > 0.02F) {
            // The veins glow in the rhythm of a heart, the more so the more was eaten
            float beat = Mth.square(Mth.square(Mth.sin(age * 0.13F))) * 0.65F + 0.35F;
            body.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(MutationModels.VEINS_TEXTURE)), light, overlay,
                    FastColor.ARGB32.color(Math.round((0.3F + 0.7F * fury) * beat * 255), 0xFF5A48));
        }
        growths(models, body, pose, buffers, light, overlay, player, age);
        if (Mutations.has(player, Mutation.WINGS) && !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ElytraItem)) {
            wings(models, body, pose, buffers, light, overlay, GrowthAnimation.wings(player, partialTick), age);
        }

        TentacleRenderer.Maw maw = TentacleRenderer.maw(player, partialTick);
        if (maw != null) maw(models, body, pose, buffers, light, overlay, player, maw);

        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        pose.pushPose();
        (right ? body.rightArm : body.leftArm).translateAndRotate(pose);
        arm(models, pose, buffers, light, overlay, player, right, GrowthAnimation.cleaver(player, partialTick),
                player.isCrouching() ? BLADE_POSE_SNEAKING : BLADE_POSE);
        pose.popPose();
    }

    private static void draw(ModelPart part, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);
    }

    /** The cleaver, or claws on a free hand. The pose is already that of the arm. */
    private static void arm(MutationModels models, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                            Player player, boolean right, float grown, Vector3f bladePose) {
        if (!player.getMainHandItem().isEmpty()) return;
        pose.pushPose();
        if (!right) pose.scale(-1, 1, 1);
        if (grown > 0) {
            ModelPart blade = models.cleaver.getChild("arm").getChild("blade");
            blade.setRotation(bladePose.x, bladePose.y, bladePose.z);
            // Shoots out in length first and thickens after that
            blade.yScale = Mth.sin(grown * Mth.HALF_PI);
            blade.xScale = blade.zScale = 0.3F + 0.7F * grown;
            draw(models.cleaver, MutationModels.CLEAVER_TEXTURE, pose, buffers, light, overlay);
        } else if (Mutations.has(player, Mutation.CLAWS)) {
            draw(models.claws, MutationModels.CLAWS_TEXTURE, pose, buffers, light, overlay);
        }
        pose.popPose();
    }

    private static void growths(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                Player player, float age) {
        int chitin = Mutations.level(player, Mutation.CHITIN);
        ResourceLocation texture = MutationModels.GROWTHS_TEXTURE;
        boolean bareChest = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        if (Mutations.has(player, Mutation.SPINES)) {
            ModelPart spines = models.growths.getChild("spines");
            for (int i = 1; i <= SPINES; i++) {
                ModelPart spine = spines.getChild("spine_" + i);
                spine.xScale = spine.yScale = spine.zScale = 1 + 0.14F * Mth.sin(age * 0.12F + i * 1.7F);
            }
            attach(body.body, spines, texture, pose, buffers, light, overlay, false);
        }
        if (chitin >= 1 && bareChest) attach(body.body, models.growths.getChild("chest"), texture, pose, buffers, light, overlay, false);
        if (chitin >= 2 && bareChest) {
            attach(body.rightArm, models.growths.getChild("shoulder"), texture, pose, buffers, light, overlay, false);
            attach(body.leftArm, models.growths.getChild("shoulder"), texture, pose, buffers, light, overlay, true);
        }
        if (chitin >= 3 && player.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && player.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
            attach(body.rightLeg, models.growths.getChild("leg"), texture, pose, buffers, light, overlay, false);
            attach(body.leftLeg, models.growths.getChild("leg"), texture, pose, buffers, light, overlay, true);
        }
    }

    /** The mouth that the absorbing tentacles come out of. */
    private static void maw(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                            Player player, TentacleRenderer.Maw maw) {
        boolean covered = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        float out = covered ? 1.15F : Mutations.has(player, Mutation.CHITIN) ? 0.8F : 0;
        models.maw.getChild("left").yRot = -maw.open() * 1.95F;
        models.maw.getChild("right").yRot = maw.open() * 1.95F;
        pose.pushPose();
        body.body.translateAndRotate(pose);
        pose.translate(0, 5.3F / 16, (-2.05F - out) / 16);
        // Tears open from a slit
        pose.scale(0.25F + 0.75F * maw.grown(), maw.grown(), maw.grown());
        draw(models.maw, MutationModels.MAW_TEXTURE, pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void attach(ModelPart to, ModelPart part, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers,
                               int light, int overlay, boolean mirror) {
        pose.pushPose();
        to.translateAndRotate(pose);
        if (mirror) pose.scale(-1, 1, 1);
        draw(part, texture, pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void wings(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              float open, float age) {
        ModelPart wing = models.wing.getChild("wing");
        ModelPart outer = wing.getChild("outer");
        float flap = Mth.sin(age * 0.18F) * (0.04F + 0.10F * open);
        wing.zRot = Mth.lerp(open, 1.05F, -0.30F) + flap;
        wing.yRot = Mth.lerp(open, -0.65F, -0.25F);
        outer.zRot = Mth.lerp(open, 0.35F, 0.22F) + flap;
        outer.yRot = Mth.lerp(open, 0.30F, 0.05F);
        attach(body.body, models.wing, MutationModels.WING_TEXTURE, pose, buffers, light, overlay, false);
        attach(body.body, models.wing, MutationModels.WING_TEXTURE, pose, buffers, light, overlay, true);
    }

    /**
     * Vanilla swings an empty hand sideways, which would slap with the flat of the blade.
     * So the whole arm is drawn here: raised first, then brought down with the teeth ahead.
     */
    static void renderChop(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (event.getHand() != InteractionHand.MAIN_HAND || player == null || player.isInvisible() || player.isScoping()
                || GrowthAnimation.cleaver(player, event.getPartialTick()) <= 0
                || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;
        float swing = event.getSwingProgress();
        float raised = swing < 0.25F ? Mth.sin(swing / 0.25F * Mth.HALF_PI) * 28
                : swing < 0.55F ? Mth.lerp(Mth.square((swing - 0.25F) / 0.3F), 28, -42)
                : -42 * (1 - Mth.sin((swing - 0.55F) / 0.45F * Mth.HALF_PI));
        float into = Mth.sin(Mth.sqrt(swing) * Mth.PI);

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        // Around the elbow, a little towards the crosshair
        pose.translate(side * 0.65F, -0.8F, -0.35F - into * 0.25F);
        pose.mulPose(Axis.YP.rotationDegrees(side * into * 10));
        pose.mulPose(Axis.XP.rotationDegrees(raised));
        pose.translate(side * -0.65F, 0.8F, 0.35F);
        // Where ItemInHandRenderer.renderPlayerArm holds a resting arm
        pose.translate(side * 0.64F, -0.6F - event.getEquipProgress() * 0.6F, -0.72F);
        pose.mulPose(Axis.YP.rotationDegrees(side * 45));
        pose.translate(-side, 3.6F, 3.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(side * 120));
        pose.mulPose(Axis.XP.rotationDegrees(200));
        pose.mulPose(Axis.YP.rotationDegrees(side * -135));
        pose.translate(side * 5.6F, 0, 0);
        if (right) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        pose.popPose();
    }

    static void renderFirstPerson(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        MutationModels models = MutationModels.baked;
        if (models == null || !Symbiosis.isSymbiote(player) || player.isInvisible()
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        PlayerModel<AbstractClientPlayer> body = renderer.getModel();
        // The same pose vanilla gives the arm in PlayerRenderer.renderHand
        body.attackTime = 0;
        body.crouching = false;
        body.swimAmount = 0;
        body.setupAnim(player, 0, 0, 0, 0, 0);
        ModelPart part = right ? body.rightArm : body.leftArm;
        part.xRot = 0;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        part.translateAndRotate(pose);
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        arm(models, pose, event.getMultiBufferSource(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player, right,
                GrowthAnimation.cleaver(player, partialTick), BLADE_POSE_FIRST_PERSON);
        pose.popPose();
    }
}
