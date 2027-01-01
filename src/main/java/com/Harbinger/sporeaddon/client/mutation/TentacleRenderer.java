package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The absorbing tentacles: burst out of the chest, wrap around the mob from both sides and pull it into the body. */
public final class TentacleRenderer {
    private static final float SHOOT_TICKS = 3;
    private static final int RETRACT_TICKS = 8;
    /** The jaws in the chest close behind the tentacles and chew. */
    private static final int CHEW_TICKS = 9;
    /** Which ones are drawn when there are fewer than six: the middle pair first, so that they stay spread out. */
    private static final int[] ORDER = {2, 3, 0, 5, 1, 4};
    private static final int REACH_POINTS = 16;
    private static final int WRAP_POINTS = 9;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static final class Shot {
        final int player, target, tentacles;
        /** To all sides, not only out of the chest. */
        final boolean burst;
        int hold, age;
        boolean released;
        /** Middle of the feet of the mob. Stays where it was last seen once the mob is gone. */
        @Nullable
        Vec3 feet;
        float width, height;

        Shot(MutationNetwork.TentacleShot shot) {
            player = shot.player();
            target = shot.target();
            hold = shot.ticks();
            burst = shot.burst();
            tentacles = Math.clamp(shot.tentacles(), 1, ORDER.length);
        }

        /** 0 while the mob is only dragged, 1 when it has gone into the body. */
        float swallowed(float partialTick) {
            return released ? 0 : Mth.square(Mth.clamp((age + partialTick - hold * 0.5F) / (hold * 0.5F), 0, 1));
        }
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    @Nullable
    private static ClientLevel level;

    private TentacleRenderer() {}

    /** No ticks mean that the player has let go of the mob. */
    public static void start(MutationNetwork.TentacleShot packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (packet.ticks() <= 0) {
            for (Shot shot : SHOTS) {
                if (shot.player == packet.player() && shot.age < shot.hold) {
                    shot.hold = shot.age;
                    shot.released = true;
                }
            }
            return;
        }
        level = minecraft.level;
        SHOTS.add(new Shot(packet));
        if (minecraft.player != null && packet.player() == minecraft.player.getId()) TentacleCamera.start(minecraft);
    }

    /** Also runs without a world, so that the camera is given back after a disconnect. */
    static void tick(Minecraft minecraft) {
        if (minecraft.level != level) {
            SHOTS.clear();
            level = minecraft.level;
        }
        if (level != null && !minecraft.isPaused()) {
            for (Shot shot : SHOTS) {
                shot.age++;
                if (shot.feet != null && shot.age < shot.hold && level.getEntity(shot.target) == null) shot.hold = shot.age;
            }
            SHOTS.removeIf(shot -> shot.age > shot.hold + RETRACT_TICKS + CHEW_TICKS);
        }
        var self = minecraft.player;
        TentacleCamera.tick(minecraft, self != null && self.isAlive() && (SHOTS.stream().anyMatch(shot -> shot.player == self.getId()) || BurstGrowth.isOut(self)));
    }

    /** The camera needs more room for it. */
    static boolean isBursting(Player player) { return SHOTS.stream().anyMatch(shot -> shot.burst && shot.player == player.getId()); }

    /** Whether the player's tentacles are out, on their way back included. */
    static boolean isBusy(Player player) { return SHOTS.stream().anyMatch(shot -> shot.player == player.getId() && shot.age < shot.hold); }

    /** How far the mouth has grown out of the chest and how wide it is open, both 0 to 1. */
    record Maw(float grown, float open) {}

    /** Null while there is nothing to see. */
    @Nullable
    static Maw maw(Player player, float partialTick) {
        float grown = 0, open = 0;
        for (Shot shot : SHOTS) {
            if (shot.player != player.getId()) continue;
            float time = shot.age + partialTick, closing = time - shot.hold - RETRACT_TICKS + 2;
            grown = Math.max(grown, Mth.clamp(Math.min(time / 2, (RETRACT_TICKS + CHEW_TICKS + shot.hold - time) / 2), 0, 1));
            open = Math.max(open, closing < 0 ? Mth.sin(Math.min(1, time / SHOOT_TICKS) * Mth.HALF_PI) * (0.92F + 0.08F * Mth.sin(time * 0.9F))
                    : closing < 2 ? 1 - closing / 2
                    : shot.released ? 0 : 0.3F * Mth.abs(Mth.sin((closing - 2) / 3 * Mth.PI)));
        }
        return grown <= 0 ? null : new Maw(grown, open);
    }

    /** The mob shrinks into the chest. {@link #afterMob} takes the pose back. */
    static void beforeMob(RenderLivingEvent.Pre<?, ?> event) {
        float swallowed = swallowed(event.getEntity(), event.getPartialTick());
        if (swallowed <= 0) return;
        float scale = size(swallowed);
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(0, lift(swallowed), 0);
        event.getPoseStack().scale(scale, scale, scale);
    }

    static void afterMob(RenderLivingEvent.Post<?, ?> event) {
        if (swallowed(event.getEntity(), event.getPartialTick()) > 0) event.getPoseStack().popPose();
    }

    private static float swallowed(Entity mob, float partialTick) {
        for (Shot shot : SHOTS) {
            if (shot.target == mob.getId()) return shot.swallowed(partialTick);
        }
        return 0;
    }

    private static float size(float swallowed) { return 1 - 0.8F * swallowed; }

    private static float lift(float swallowed) { return 0.45F * swallowed; }

    static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        MutationModels models = MutationModels.baked;
        if (SHOTS.isEmpty() || models == null || minecraft.level == null) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = minecraft.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(MutationModels.TENTACLE_TEXTURE);

        for (Shot shot : SHOTS) {
            if (!(minecraft.level.getEntity(shot.player) instanceof Player player)) continue;
            Entity target = minecraft.level.getEntity(shot.target);
            if (target != null) {
                float swallowed = shot.swallowed(partialTick);
                shot.feet = target.getPosition(partialTick).add(0, lift(swallowed), 0);
                shot.width = target.getBbWidth() * size(swallowed);
                shot.height = target.getBbHeight() * size(swallowed);
            }
            if (shot.feet == null) continue;
            float time = shot.age + partialTick;
            float reach = Math.min(Math.min(time / SHOOT_TICKS, (shot.hold + RETRACT_TICKS - time) / RETRACT_TICKS), 1);
            if (reach <= 0) continue;

            boolean ownEyes = player == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
            float yaw = (ownEyes ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            if (shot.burst) {
                Vec3 way = shot.feet.subtract(player.getPosition(partialTick)).multiply(1, 0, 1);
                if (way.lengthSqr() > 0.01) forward = way.normalize();
            }
            Vec3 chest = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.62, 0).add(forward.scale(0.08));
            int light = LevelRenderer.getLightColor(minecraft.level, BlockPos.containing(chest.add(forward.scale(0.3))));
            for (int i = 0; i < shot.tentacles; i++) {
                draw(models, path(shot, chest, forward, ORDER[i], time), reach, event.getPoseStack(), event.getCamera().getPosition(),
                        buffers.getBuffer(type), light, 1);
            }
        }
        buffers.endBatch(type);
    }

    /** A bow from the chest to one side of the mob, then half a turn around it. */
    private static List<Vec3> path(Shot shot, Vec3 chest, Vec3 forward, int index, float time) {
        int side = index % 2 == 0 ? 1 : -1;
        int row = index / 2 - 1;
        Vec3 right = forward.cross(UP);
        Vec3 root = chest.add(right.scale(side * 0.08)).add(0, -row * 0.12, 0);

        Vec3 middle = shot.feet.add(0, shot.height * (0.5 - row * 0.26), 0);
        Vec3 flat = middle.subtract(chest).multiply(1, 0, 1);
        double distance = flat.length();
        Vec3 away = distance < 0.3 ? forward : flat.scale(1 / distance);
        Vec3 beside = away.cross(UP).scale(side);
        double radius = shot.width * 0.5 + 0.08;

        Vec3 entry = around(middle, beside, away, radius, -0.5F);
        Vec3 along = beside.scale(Mth.sin(0.5F)).add(away.scale(Mth.cos(0.5F)));
        double bow = Math.max(0.35, distance * 0.35);
        Vec3 out = root.add(forward.scale(bow)).add(right.scale(side * (0.75 - Math.abs(row) * 0.2))).add(0, -row * 0.55, 0);
        Vec3 in = entry.subtract(along.scale(bow)).add(beside.scale(0.2));

        List<Vec3> points = new ArrayList<>(REACH_POINTS + WRAP_POINTS);
        for (int i = 0; i < REACH_POINTS; i++) {
            float t = (float) i / REACH_POINTS, s = 1 - t;
            double wave = Mth.sin(t * 8 - time * 0.8F + index * 1.3F) * 0.07 * Mth.sin(t * Mth.PI);
            points.add(root.scale(s * s * s).add(out.scale(3 * s * s * t)).add(in.scale(3 * s * t * t)).add(entry.scale(t * t * t))
                    .add(right.scale(wave)).add(0, wave, 0));
        }
        for (int i = 0; i < WRAP_POINTS; i++) {
            float turn = (float) i / (WRAP_POINTS - 1);
            points.add(around(middle, beside, away, radius, Mth.lerp(turn, -0.5F, 2.4F)).add(0, turn * 0.12, 0));
        }
        return points;
    }

    private static Vec3 around(Vec3 middle, Vec3 beside, Vec3 away, double radius, float angle) {
        return middle.add(beside.scale(Mth.cos(angle) * radius)).add(away.scale(Mth.sin(angle) * radius));
    }

    /** A chain of segments through the points, {@code reach} of it. */
    static void draw(MutationModels models, List<Vec3> points, float reach, PoseStack pose, Vec3 camera, VertexConsumer buffer, int light, float size) {
        float end = reach * (points.size() - 1);
        for (int i = 0; i < end; i++) {
            Vec3 from = points.get(i);
            boolean last = i + 1 >= end;
            Vec3 step = points.get(i + 1).subtract(from).scale(Math.min(1, end - i));
            double length = step.length();
            if (length < 1.0E-4) continue;
            pose.pushPose();
            pose.translate(from.x - camera.x, from.y - camera.y, from.z - camera.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(step.x, step.z)));
            pose.mulPose(Axis.XP.rotation((float) Math.acos(Mth.clamp(step.y / length, -1, 1))));
            float share = i / end;
            // Swollen where it leaves the body
            float thick = Mth.lerp(share, 0.62F, 0.34F) + 0.25F * Mth.square(Math.max(0, 1 - share * 5));
            thick *= size;
            pose.pushPose();
            // The model segment is four units long
            pose.scale(thick, (float) (length * 4 * 1.12), thick);
            models.tentacle.getChild("segment").render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            if (last) {
                pose.translate(0, length, 0);
                pose.scale(thick * 1.3F, thick * 1.3F, thick * 1.3F);
                models.tentacle.getChild("tip").render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
    }
}
