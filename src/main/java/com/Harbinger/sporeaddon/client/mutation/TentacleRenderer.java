package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** The absorbing tentacle: shoots from the hand to the mob, holds it and pulls back in. */
public final class TentacleRenderer {
    private static final float SHOOT_TICKS = 3;
    private static final int RETRACT_TICKS = 4;
    private static final double SEGMENT = 0.22;

    private static final class Shot {
        final int player, target, hold;
        int age;
        Vec3 end = Vec3.ZERO;

        Shot(MutationNetwork.TentacleShot shot) {
            player = shot.player();
            target = shot.target();
            hold = shot.ticks();
        }
    }

    private static final List<Shot> SHOTS = new ArrayList<>();

    private TentacleRenderer() {}

    public static void start(MutationNetwork.TentacleShot shot) { SHOTS.add(new Shot(shot)); }

    static void tick() { SHOTS.removeIf(shot -> ++shot.age > shot.hold + RETRACT_TICKS); }

    static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        MutationModels models = MutationModels.baked;
        if (SHOTS.isEmpty() || models == null || minecraft.level == null) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = minecraft.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(MutationModels.TENTACLE_TEXTURE);
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();

        for (Shot shot : SHOTS) {
            if (!(minecraft.level.getEntity(shot.player) instanceof Player player)) continue;
            Entity target = minecraft.level.getEntity(shot.target);
            if (target != null) shot.end = target.getPosition(partialTick).add(0, target.getBbHeight() * 0.55, 0);
            if (shot.end == Vec3.ZERO) continue;
            Vec3 start = hand(minecraft, player, partialTick);
            float time = shot.age + partialTick;
            float reach = time < SHOOT_TICKS ? time / SHOOT_TICKS : Mth.clamp((shot.hold + RETRACT_TICKS - time) / RETRACT_TICKS, 0, 1);
            Vec3 way = shot.end.subtract(start).scale(reach);
            int segments = Mth.clamp(Mth.ceil(way.length() / SEGMENT), 1, 80);
            Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();

            Vec3 from = start;
            for (int i = 1; i <= segments; i++) {
                float share = (float) i / segments;
                // Waves in the middle, still at both ends
                double wave = Mth.sin(share * 9 - time * 0.9F) * 0.16 * Mth.sin(share * Mth.PI);
                double arc = Mth.sin(share * Mth.PI) * 0.18;
                Vec3 to = start.add(way.scale(share)).add(side.scale(wave)).add(0, arc, 0);
                Vec3 step = to.subtract(from);
                double length = step.length();
                if (length < 1.0E-4) continue;
                pose.pushPose();
                pose.translate(from.x - camera.x, from.y - camera.y, from.z - camera.z);
                pose.mulPose(Axis.YP.rotation((float) Math.atan2(step.x, step.z)));
                pose.mulPose(Axis.XP.rotation((float) Math.acos(Mth.clamp(step.y / length, -1, 1))));
                float thick = Mth.lerp(share, 1.15F, 0.6F);
                // The model segment is four units long
                pose.scale(thick, (float) (length * 4 * 1.08), thick);
                int light = LevelRenderer.getLightColor(minecraft.level, BlockPos.containing(from));
                models.tentacle.getChild("segment").render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
                if (i == segments) {
                    pose.translate(0, 0.25F, 0);
                    pose.scale(1, (float) (1 / (length * 4)), 1);
                    models.tentacle.getChild("tip").render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
                }
                pose.popPose();
                from = to;
            }
        }
        buffers.endBatch(type);
    }

    private static Vec3 hand(Minecraft minecraft, Player player, float partialTick) {
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
            Vec3 look = player.getViewVector(partialTick);
            Vec3 up = player.getUpVector(partialTick);
            return player.getEyePosition(partialTick).add(look.scale(0.7)).add(look.cross(up).scale(0.45 * side)).add(up.scale(-0.4));
        }
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        return player.getPosition(partialTick).add(
                -Mth.cos(yaw) * 0.36 * side - Mth.sin(yaw) * 0.3, player.getBbHeight() * 0.55, -Mth.sin(yaw) * 0.36 * side + Mth.cos(yaw) * 0.3);
    }
}
