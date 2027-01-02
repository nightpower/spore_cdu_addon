package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.resources.PlayerSkin;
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
    /** The same in first person: the teeth look at the ground, the flat of the blade is seen and the crosshair stays free. */
    private static final Vector3f BLADE_POSE_FIRST_PERSON = new Vector3f(-70, 60, -112).mul(Mth.DEG_TO_RAD);
    private static final int SPINES = 6;
    /** Blocks from which on the scutes are not worth their many faces. */
    private static final double FLAT_FROM = 28;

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
        if (Mutations.has(player, Mutation.CHITIN)) {
            chitin(models, body, pose, buffers, light, overlay, player, age);
            ChitinFungi.render(models, body, pose, buffers, light, overlay, player, Mutations.level(player, Mutation.CHITIN), age);
        }
        growths(models, body, pose, buffers, light, overlay, player, age);
        BurstGrowth.render(models, body, pose, buffers, light, overlay, player, partialTick, Mutations.level(player, Mutation.CHITIN));
        if (Mutations.has(player, Mutation.WINGS) && !SkillEffects.isInCocoon(player) && !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ElytraItem)) {
            wings(models, body, pose, buffers, light, overlay, player, GrowthAnimation.wings(player, partialTick), age);
        }

        if (!SkillEffects.isInCocoon(player)) MandaraRenderer.render(body.body, pose, buffers, light, overlay, player, partialTick);
        TentacleRenderer.Maw maw = TentacleRenderer.maw(player, partialTick);
        // The maw opens in the same place and swallows the heart for that time
        if (maw == null && Mutations.has(player, Mutation.CHITIN)) heart(models, body, pose, buffers, light, overlay, player, age);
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
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true), feeler = GrowthAnimation.feeler(player, partialTick);
        pose.pushPose();
        if (!right) pose.scale(-1, 1, 1);
        if (feeler > 0 && grown <= 0) {
            OreRenderer.hand(models, pose, buffers, light, overlay, player, feeler, partialTick);
        } else if (grown > 0) {
            ModelPart blade = models.cleaver.getChild("arm").getChild("blade");
            blade.setRotation(bladePose.x, bladePose.y, bladePose.z);
            // Shoots out in length first and thickens after that
            blade.yScale = Mth.sin(grown * Mth.HALF_PI);
            blade.xScale = blade.zScale = 0.3F + 0.7F * grown;
            draw(models.cleaver, MutationModels.CLEAVER_TEXTURE, pose, buffers, light, overlay);
            pose.pushPose();
            blade.translateAndRotate(pose);
            models.blade.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CleaverMesh.TEXTURE)), player.level().getGameTime(), light, overlay);
            pose.popPose();
        } else if (Mutations.has(player, Mutation.CLAWS)) {
            draw(models.claws, MutationModels.CLAWS_TEXTURE, pose, buffers, light, overlay);
            if (player instanceof AbstractClientPlayer client) {
                ChitinFungi.renderClaws(models, pose, buffers, light, overlay, client, Mutations.level(player, Mutation.CLAWS));
            }
        }
        pose.popPose();
    }

    private static String armOf(AbstractClientPlayer player) { return player.getSkin().model() == PlayerSkin.Model.SLIM ? "slim_arm" : "arm"; }

    /** Two beats and a pause like a heart, 0 to 1. */
    static float heartbeat(float time) {
        float t = Mth.frac(time / 34);
        float first = (t - 0.14F) / 0.07F, second = (t - 0.36F) / 0.08F;
        return Math.min(1, (float) (Math.exp(-first * first) + 0.65 * Math.exp(-second * second)));
    }

    /** Patches from head to foot, with the skin between them. They swell with every beat. Worn armor simply lies over them. */
    private static void chitin(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                               AbstractClientPlayer player, float age) {
        String arm = armOf(player);
        chitin(models, body.head, "head", pose, buffers, light, overlay, player, age, false);
        chitin(models, body.body, "body", pose, buffers, light, overlay, player, age, false);
        chitin(models, body.rightArm, arm, pose, buffers, light, overlay, player, age, false);
        chitin(models, body.leftArm, arm, pose, buffers, light, overlay, player, age, true);
        chitin(models, body.rightLeg, "leg", pose, buffers, light, overlay, player, age, false);
        chitin(models, body.leftLeg, "leg", pose, buffers, light, overlay, player, age, true);
    }

    private static void chitin(MutationModels models, ModelPart on, String name, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                               AbstractClientPlayer player, float age, boolean mirror) {
        int level = Math.clamp(Mutations.level(player, Mutation.CHITIN), 1, 3) - 1;
        float beat = heartbeat(HeartPace.time(player, age));
        ModelPart hull = models.chitin.getChild(name);
        // A heavy shell lifts about as far as a thin crust, not three times as far
        float swell = 0.45F / Mth.sqrt(MutationModels.thickness(level + 1));
        int glow = FastColor.ARGB32.color(Math.round(255 * (0.12F + 0.88F * beat)), 0xFFFFFF);
        // Below worn armor and the flesh of a burst there is only room for a flat skin, and from afar nobody sees the difference
        ScuteMesh.Part scutes = isPressedFlat(player, name) || isFar(player) ? null : models.scutes[level].part(name);
        pose.pushPose();
        on.translateAndRotate(pose);
        if (mirror) pose.scale(-1, 1, 1);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.CHITIN_TEXTURES[level]));
        if (scutes == null) hull.render(pose, buffer, light, overlay);
        else scutes.render(pose, buffer, 1 + swell * beat, light, overlay);
        buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(MutationModels.CHITIN_GLOW_TEXTURES[level]));
        if (scutes == null) hull.render(pose, buffer, light, overlay, glow);
        else scutes.renderGlow(pose, buffer, 1 + swell * beat, light, overlay, glow);
        pose.popPose();
    }

    /** The fungal heart in the middle of the chest sets the pace for everything else. It races near enemies and while a burst builds up. */
    private static void heart(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              AbstractClientPlayer player, float age) {
        if (!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) return;
        float beat = heartbeat(HeartPace.time(player, age) + 1);
        float size = 0.44F + 0.04F * Mutations.level(player, Mutation.CHITIN);
        pose.pushPose();
        body.body.translateAndRotate(pose);
        pose.translate(0, 5.5F / 16, (-2F - 0.4F * MutationModels.thickness(Mutations.level(player, Mutation.CHITIN))) / 16);
        pose.scale(size * (1 + 0.16F * beat), size * (1 + 0.09F * beat), size * (0.7F + 0.3F * beat));
        // The cap lifts with the beat like that of a mushroom that lets its spores go
        models.heart.getChild("cap").y = -0.35F * beat;
        models.heart.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.HEART_TEXTURE)), light, overlay);
        models.heart.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(MutationModels.HEART_GLOW_TEXTURE)), light, overlay,
                FastColor.ARGB32.color(Math.round(255 * (0.2F + 0.8F * beat)), 0xFFFFFF));
        pose.popPose();
    }

    private static boolean isFar(AbstractClientPlayer player) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(player.position()) > FLAT_FROM * FLAT_FROM;
    }

    private static boolean isPressedFlat(AbstractClientPlayer player, String name) {
        return switch (name) {
            case "head" -> !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || BurstGrowth.hides(player, BurstGrowth.Limb.HEAD);
            case "body" -> !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || BurstGrowth.hides(player, BurstGrowth.Limb.BODY);
            case "leg" -> !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty() || !player.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                    || BurstGrowth.hides(player, BurstGrowth.Limb.LEG);
            default -> !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || BurstGrowth.hides(player, BurstGrowth.Limb.ARM);
        };
    }

    private static void growths(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                Player player, float age) {
        ResourceLocation texture = MutationModels.GROWTHS_TEXTURE;
        if (Mutations.has(player, Mutation.SPINES)) {
            ModelPart spines = models.growths.getChild("spines");
            for (int i = 1; i <= SPINES; i++) {
                ModelPart spine = spines.getChild("spine_" + i);
                spine.xScale = spine.yScale = spine.zScale = 1 + 0.14F * Mth.sin(age * 0.12F + i * 1.7F);
            }
            attach(body.body, spines, texture, pose, buffers, light, overlay, false);
        }
    }

    /** The mouth that the absorbing tentacles come out of. */
    private static void maw(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                            Player player, TentacleRenderer.Maw maw) {
        boolean covered = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        float out = covered ? 1.15F : Mutations.has(player, Mutation.CHITIN) ? 1.3F : 0;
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
                              AbstractClientPlayer player, float open, float age) {
        ModelPart wing = models.wing.getChild("wing");
        ModelPart outer = wing.getChild("outer");
        float flap = Mth.sin(age * 0.18F) * (0.04F + 0.10F * open);
        wing.zRot = Mth.lerp(open, 1.05F, -0.30F) + flap;
        wing.yRot = Mth.lerp(open, -0.65F, -0.25F);
        outer.zRot = Mth.lerp(open, 0.35F, 0.22F) + flap;
        outer.yRot = Mth.lerp(open, 0.30F, 0.05F);
        for (int side : new int[]{1, -1}) {
            pose.pushPose();
            body.body.translateAndRotate(pose);
            pose.scale(side, 1, 1);
            draw(models.wing, MutationModels.WING_TEXTURE, pose, buffers, light, overlay);
            ChitinFungi.renderWing(models, pose, buffers, light, overlay, player, age);
            pose.popPose();
        }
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
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (Mutations.has(player, Mutation.CHITIN)) {
            chitin(models, part, armOf(player), pose, event.getMultiBufferSource(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player,
                    player.tickCount + partialTick, !right);
        }
        if (right && Mutations.has(player, Mutation.CHITIN)) {
            ChitinFungi.renderArm(models, part, pose, event.getMultiBufferSource(), event.getPackedLight(), player, Mutations.level(player, Mutation.CHITIN));
        }
        BurstGrowth.renderArm(models, part, !right, armOf(player), pose, event.getMultiBufferSource(), event.getPackedLight(), player, partialTick,
                Mutations.level(player, Mutation.CHITIN));
        part.translateAndRotate(pose);
        arm(models, pose, event.getMultiBufferSource(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player, right,
                GrowthAnimation.cleaver(player, partialTick), BLADE_POSE_FIRST_PERSON);
        pose.popPose();
    }
}
