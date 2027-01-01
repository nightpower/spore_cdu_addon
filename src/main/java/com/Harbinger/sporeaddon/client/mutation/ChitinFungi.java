package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/** Fungi like those of Spore that grow out of the chitin, the claws and the wings. Placed by hand, a different set on each side. */
final class ChitinFungi {
    private enum On { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, CLAWS, WING, OUTER_WING }

    private static final float FRONT = 0, RIGHT = 90, BACK = 180, LEFT = -90;
    /** How far a mushroom leans out of a wall: it still wants to grow up. */
    private static final float OUT = 62, TOP = 8;
    /** A pixel of the pictures of Spore in units of the player. */
    private static final float PIXEL = 0.28F;

    /** @param level of the mutation from which on it is there; the place is on the skin in units of that part; {@code yaw} is the side it looks to */
    private record Fungus(On on, int level, String shape, float x, float y, float z, float yaw, float lean, float size) {}

    private static final Fungus[] ALL = {
            // Only here and there, and none in front
            new Fungus(On.RIGHT_ARM, 1, "mushroom", -2.4F, -2.3F, 0.8F, RIGHT, TOP + 14, 1.05F),
            new Fungus(On.BODY, 1, "bulb", -1.5F, 3F, 2.2F, BACK, OUT, 0.9F),
            new Fungus(On.HEAD, 2, "mushroom", -2.6F, -8.5F, 1.6F, RIGHT, TOP + 6, 1),
            new Fungus(On.LEFT_ARM, 2, "bulb", 1.8F, -2.3F, 0.6F, LEFT, TOP + 10, 0.75F),
            new Fungus(On.BODY, 3, "shelf", -1.8F, 10F, 2.2F, BACK, 0, 0.8F),
            new Fungus(On.LEFT_LEG, 3, "bulb", 2.2F, 3.4F, 0.2F, LEFT, OUT, 0.8F),
    };

    /** On the sleeve of the claws, none in front: it would hide the view in first person. */
    private static final Fungus[] ON_CLAWS = {
            new Fungus(On.CLAWS, 1, "mushroom", -3.3F, 4.4F, 1.1F, RIGHT, OUT, 0.95F),
            new Fungus(On.CLAWS, 20, "bulb", -1.5F, 7F, 2.3F, BACK, OUT, 0.8F),
    };

    /** On the upper edge and on the side that looks away from the body, the other one lies on the back when the wings are folded. */
    private static final Fungus[] ON_WINGS = {
            new Fungus(On.WING, 1, "mushroom", 3.2F, -0.8F, 0, BACK, TOP + 8, 1.05F),
            new Fungus(On.WING, 1, "shelf", 5F, 7.6F, 0, BACK, 0, 0.9F),
            new Fungus(On.OUTER_WING, 1, "bulb", 5, -0.6F, 0, BACK, TOP + 10, 0.85F),
    };

    private ChitinFungi() {}

    /** The pose is that of the arm, mirrored for the left one. */
    static void renderClaws(MutationModels models, PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer player, int level) {
        float age = player.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        for (Fungus fungus : ON_CLAWS) {
            if (fungus.level <= level) place(models, fungus, fungus.x, 0, pose, buffers, light, overlay, player, age);
        }
    }

    /** The pose is that of the body, mirrored for the other wing. */
    static void renderWing(MutationModels models, PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer player, float age) {
        ModelPart wing = models.wing.getChild("wing");
        for (Fungus fungus : ON_WINGS) {
            pose.pushPose();
            wing.translateAndRotate(pose);
            if (fungus.on == On.OUTER_WING) wing.getChild("outer").translateAndRotate(pose);
            place(models, fungus, fungus.x, 0, pose, buffers, light, overlay, player, age);
            pose.popPose();
        }
    }

    static void render(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       AbstractClientPlayer player, int level, float age) {
        for (Fungus fungus : ALL) {
            if (fungus.level > level || isCovered(player, fungus.on)) continue;
            ModelPart part = switch (fungus.on) {
                case HEAD -> body.head;
                case BODY -> body.body;
                case RIGHT_ARM -> body.rightArm;
                case LEFT_ARM -> body.leftArm;
                case RIGHT_LEG -> body.rightLeg;
                case LEFT_LEG -> body.leftLeg;
                default -> throw new IllegalStateException();
            };
            draw(models, fungus, part, pose, buffers, light, overlay, player, level, age);
        }
    }

    /** The right arm in first person. */
    static void renderArm(MutationModels models, ModelPart arm, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, int level) {
        if (isCovered(player, On.RIGHT_ARM)) return;
        for (Fungus fungus : ALL) {
            if (fungus.on == On.RIGHT_ARM && fungus.level <= level) {
                draw(models, fungus, arm, pose, buffers, light, OverlayTexture.NO_OVERLAY, player, level,
                        player.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            }
        }
    }

    /** By worn armor, or by the flesh of a burst. */
    private static boolean isCovered(AbstractClientPlayer player, On on) {
        return switch (on) {
            case HEAD -> wears(player, EquipmentSlot.HEAD) || BurstGrowth.hides(player, BurstGrowth.Limb.HEAD);
            case BODY -> wears(player, EquipmentSlot.CHEST) || BurstGrowth.hides(player, BurstGrowth.Limb.BODY);
            case RIGHT_ARM, LEFT_ARM -> wears(player, EquipmentSlot.CHEST) || BurstGrowth.hides(player, BurstGrowth.Limb.ARM);
            case RIGHT_LEG, LEFT_LEG -> wears(player, EquipmentSlot.LEGS) || wears(player, EquipmentSlot.FEET)
                    || BurstGrowth.hides(player, BurstGrowth.Limb.LEG);
            default -> false;
        };
    }

    private static boolean wears(AbstractClientPlayer player, EquipmentSlot slot) { return !player.getItemBySlot(slot).isEmpty(); }

    private static void draw(MutationModels models, Fungus fungus, ModelPart on, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                             AbstractClientPlayer player, int level, float age) {
        float x = fungus.x;
        // A slim arm ends one unit earlier
        if ((fungus.on == On.RIGHT_ARM || fungus.on == On.LEFT_ARM) && Math.abs(x) > 2 && player.getSkin().model() == PlayerSkin.Model.SLIM) {
            x -= Math.signum(x);
        }
        pose.pushPose();
        on.translateAndRotate(pose);
        place(models, fungus, x, MutationModels.thickness(level) / 16, pose, buffers, light, overlay, player, age);
        pose.popPose();
    }

    /** @param out how far the surface is raised there */
    private static void place(MutationModels models, Fungus fungus, float x, float out, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              AbstractClientPlayer player, float age) {
        pose.pushPose();
        pose.translate(x / 16, fungus.y / 16, fungus.z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(fungus.yaw));
        // Out of the raised scutes, not out of the skin below them
        boolean wall = fungus.lean > 30 || fungus.shape.equals("shelf");
        pose.translate(0, wall ? 0 : -0.35F * out, wall ? -0.6F * out : 0);
        // They breathe a little and jump with the heartbeat of the chitin
        float size = PIXEL * fungus.size * (1 + 0.03F * Mth.sin(age * 0.09F + fungus.x * 3 + fungus.y) + 0.1F * MutationLayer.heartbeat(HeartPace.time(player, age) - 2));
        pose.scale(size, size, size);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.FUNGI_TEXTURE));
        pose.pushPose();
        if (wall) pose.mulPose(Axis.XP.rotationDegrees(90));
        models.fungi.getChild("foot").render(pose, buffer, light, overlay);
        pose.popPose();
        if (wall && (fungus.on == On.CLAWS || fungus.on == On.WING || fungus.on == On.OUTER_WING)) {
            // These are flat enough for threads
            pose.pushPose();
            pose.translate(0, 0, -0.4F / 16);
            models.fungi.getChild("threads").render(pose, buffer, light, overlay);
            pose.popPose();
        }
        pose.mulPose(Axis.XP.rotationDegrees(fungus.lean));
        if (fungus.shape.equals("shelf")) {
            models.shelf.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.SHELF_TEXTURE)), light, overlay);
        } else {
            models.fungi.getChild(fungus.shape).render(pose, buffer, light, overlay);
        }
        pose.popPose();
    }
}
