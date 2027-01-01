package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.vertex.PoseStack;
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

/** Fungi like those of Spore that grow out of the chitin, more of them with every level. Placed by hand, a different set on each side. */
final class ChitinFungi {
    private enum On { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

    private static final float FRONT = 0, RIGHT = 90, BACK = 180, LEFT = -90;
    /** How far a mushroom leans out of a wall: it still wants to grow up. */
    private static final float OUT = 62, TOP = 8;

    /** @param level of the chitin from which on it is there; the place is on the skin in units of that part; {@code yaw} is the side it looks to */
    private record Fungus(On on, int level, String shape, float x, float y, float z, float yaw, float lean, float size) {}

    private static final Fungus[] ALL = {
            // Shelves climb over the right side of the chest, mushrooms stand on the shoulder
            new Fungus(On.BODY, 1, "shelf", -2.9F, 1F, -2.2F, FRONT + 18, 0, 0.7F),
            new Fungus(On.BODY, 1, "mushroom", -2.9F, 8.4F, -2.2F, FRONT + 12, OUT, 0.55F),
            new Fungus(On.RIGHT_ARM, 1, "mushroom", -2.4F, -2.3F, 0.8F, RIGHT, TOP + 14, 1.05F),
            new Fungus(On.RIGHT_ARM, 1, "bulb", -0.6F, -2.3F, -1F, FRONT, TOP, 0.8F),
            new Fungus(On.BODY, 1, "bulb", -1.5F, 3F, 2.2F, BACK, OUT, 0.9F),
            new Fungus(On.BODY, 2, "shelf", 2.4F, 8.6F, -2.2F, FRONT - 10, 0, 0.7F),
            new Fungus(On.BODY, 2, "mushroom", 1.4F, 4.6F, 2.2F, BACK, OUT, 1),
            new Fungus(On.BODY, 2, "bulb", 0.2F, 6.2F, 2.2F, BACK + 20, OUT + 10, 0.7F),
            new Fungus(On.RIGHT_ARM, 2, "shelf", -3.2F, 5.6F, 0.4F, RIGHT, 0, 0.8F),
            new Fungus(On.LEFT_ARM, 2, "shelf", 3.2F, 0.4F, 0, LEFT, 0, 0.9F),
            new Fungus(On.LEFT_ARM, 2, "bulb", 1.8F, -2.3F, 0.6F, LEFT, TOP + 10, 0.75F),
            new Fungus(On.HEAD, 2, "mushroom", -2.6F, -8.5F, 1.6F, RIGHT, TOP + 6, 1),
            new Fungus(On.HEAD, 2, "bulb", -1F, -8.5F, 2.9F, BACK, TOP + 10, 0.75F),
            new Fungus(On.HEAD, 3, "shelf", -4.5F, -5.6F, 1.4F, RIGHT, 0, 0.85F),
            new Fungus(On.HEAD, 3, "mushroom", 1.6F, -8.5F, 2.7F, BACK, TOP + 16, 0.7F),
            new Fungus(On.BODY, 3, "shelf", -1.8F, 9.4F, 2.2F, BACK, 0, 0.8F),
            new Fungus(On.BODY, 3, "bulb", 3F, 10.4F, -2.2F, FRONT - 15, OUT + 6, 0.55F),
            new Fungus(On.LEFT_ARM, 3, "mushroom", 3.2F, 6.2F, 0.4F, LEFT, OUT, 0.75F),
            new Fungus(On.RIGHT_ARM, 3, "bulb", -3.2F, 3.4F, -1F, RIGHT - 20, OUT, 0.7F),
            new Fungus(On.RIGHT_LEG, 2, "shelf", -2.2F, 2.4F, -0.4F, RIGHT, 0, 0.8F),
            new Fungus(On.RIGHT_LEG, 3, "mushroom", -0.8F, 7.6F, -2.2F, FRONT, OUT, 0.65F),
            new Fungus(On.LEFT_LEG, 3, "shelf", 0.6F, 7.6F, -2.2F, FRONT, 0, 0.75F),
            new Fungus(On.LEFT_LEG, 3, "bulb", 2.2F, 3.4F, 0.2F, LEFT, OUT, 0.8F),
    };

    private ChitinFungi() {}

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
        pose.translate(x / 16, fungus.y / 16, fungus.z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(fungus.yaw));
        // Out of the raised scutes, not out of the skin below them
        boolean wall = fungus.lean > 30 || fungus.shape.equals("shelf");
        float out = MutationModels.thickness(level) / 16;
        pose.translate(0, wall ? 0 : -0.35F * out, wall ? -0.6F * out : 0);
        pose.mulPose(Axis.XP.rotationDegrees(fungus.lean));
        // They breathe a little and jump with the heartbeat of the chitin
        float size = fungus.size * (1 + 0.03F * Mth.sin(age * 0.09F + fungus.x * 3 + fungus.y) + 0.1F * MutationLayer.heartbeat(HeartPace.time(player, age) - 2));
        pose.scale(size, size, size);
        models.fungi.getChild(fungus.shape).render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.FUNGI_TEXTURE)), light, overlay);
        pose.popPose();
    }
}
