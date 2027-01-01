package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** Draws the harpoon, the bone spikes and the wave of the heart into the world. */
final class SkillRenderer {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int ROPE_POINTS = 22, CLAWS = 5;
    private static final float WAVE_HEIGHT = 1.1F;

    private SkillRenderer() {}

    static void render(RenderLevelStageEvent event, ClientLevel level) {
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        if (!SkillEffects.HOOKS.isEmpty()) {
            RenderType type = RenderType.entityCutoutNoCull(MutationModels.TENTACLE_TEXTURE);
            for (SkillEffects.Hook hook : SkillEffects.HOOKS) harpoon(hook, level, partialTick, pose, camera, buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        if (!SkillEffects.SPIKES.isEmpty()) {
            RenderType type = RenderType.entityCutoutNoCull(texture("bone_spike"));
            for (SkillEffects.Spike spike : SkillEffects.SPIKES) spike(spike, level, partialTick, pose, camera, buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        if (!SkillEffects.PULSES.isEmpty()) {
            RenderType type = RenderType.entityTranslucentEmissive(texture("heart_wave"));
            for (SkillEffects.Pulse pulse : SkillEffects.PULSES) {
                wave(pulse, pulse.age + partialTick, 1, pose, camera, buffers.getBuffer(type));
                wave(pulse, pulse.age + partialTick - SkillEffects.Pulse.SECOND, 0.6F, pose, camera, buffers.getBuffer(type));
            }
            buffers.endBatch(type);
        }
    }

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(com.Harbinger.sporeaddon.SporeAddon.MODID, "textures/entity/mutation/" + name + ".png");
    }

    private static void harpoon(SkillEffects.Hook hook, ClientLevel level, float partialTick, PoseStack pose, Vec3 camera, VertexConsumer buffer) {
        if (!(level.getEntity(hook.player) instanceof Player player)) return;
        Vec3 anchor = hook.anchor(level, partialTick);
        if (anchor == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        boolean ownEyes = player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float yaw = (ownEyes ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = forward.cross(UP);
        // Out of the shoulder; in first person from the lower corner of the view
        Vec3 from = ownEyes ? camera.add(player.getViewVector(partialTick).scale(0.25)).add(right.scale(side * 0.38)).add(0, -0.42, 0)
                : player.getPosition(partialTick).add(0, player.getBbHeight() * 0.7, 0).add(right.scale(side * 0.28)).add(forward.scale(0.1));
        Vec3 way = anchor.subtract(from);
        double length = way.length();
        if (length < 0.2) return;
        float time = hook.age + partialTick;
        float flight = Math.max(1, (float) length / SkillEffects.Hook.FLIGHT);
        float reach = Math.min(1, time / flight);
        if (hook.endedAt >= 0) reach = Math.min(reach, 1 - (time - hook.endedAt) / SkillEffects.Hook.RETRACT);
        if (reach <= 0.02F) return;

        Vec3 ahead = way.scale(1 / length);
        Vec3 beside = Math.abs(ahead.y) > 0.95 ? new Vec3(1, 0, 0) : ahead.cross(UP).normalize();
        Vec3 over = beside.cross(ahead);
        // It whips on its way and is taut as soon as it holds
        float loose = reach < 1 ? 1 : 0.12F + 0.88F * (float) Math.exp(-(time - flight) * 0.7F);
        double swing = Math.min(0.45, length * 0.06) * loose;
        List<Vec3> points = new ArrayList<>(ROPE_POINTS + 1);
        for (int i = 0; i <= ROPE_POINTS; i++) {
            float part = (float) i / ROPE_POINTS, belly = Mth.sin(part * Mth.PI);
            points.add(from.add(way.scale(part)).add(beside.scale(Mth.sin(part * 11 - time * 1.3F) * swing * belly))
                    .add(over.scale(Mth.cos(part * 9 - time * 1.1F) * swing * belly)));
        }
        BlockPos middle = BlockPos.containing(from.add(way.scale(0.5)));
        int light = Math.max(LevelRenderer.getLightColor(level, BlockPos.containing(from)), LevelRenderer.getLightColor(level, middle));
        TentacleRenderer.draw(MutationModels.baked, points, reach, pose, camera, buffer, light, 0.85F);
        if (reach < 1) return;
        // Small arms that dig in around the place where it holds
        float grip = Mth.clamp((time - flight) / 2, 0, 1);
        double wide = hook.target >= 0 ? 0.4 : 0.28;
        Vec3 root = anchor.subtract(ahead.scale(0.3));
        for (int i = 0; i < CLAWS && grip > 0; i++) {
            float angle = Mth.TWO_PI * i / CLAWS + 0.4F;
            Vec3 out = beside.scale(Mth.cos(angle)).add(over.scale(Mth.sin(angle)));
            TentacleRenderer.draw(MutationModels.baked, List.of(root, root.add(out.scale(wide * 0.7)).add(ahead.scale(0.05)),
                    anchor.add(out.scale(wide)).subtract(ahead.scale(0.08)), anchor.add(out.scale(wide * 0.85)).add(ahead.scale(0.12))),
                    grip, pose, camera, buffer, light, 0.4F);
        }
    }

    /** A bent, four-sided horn that grows out of the ground. */
    private static void spike(SkillEffects.Spike spike, ClientLevel level, float partialTick, PoseStack pose, Vec3 camera, VertexConsumer buffer) {
        float out = spike.out(partialTick);
        if (out <= 0) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(spike.at.add(0, 0.5, 0)));
        pose.pushPose();
        pose.translate(spike.at.x - camera.x, spike.at.y - camera.y - (1 - out) * spike.height - 0.05, spike.at.z - camera.z);
        pose.mulPose(Axis.YP.rotation(spike.yaw));
        pose.mulPose(Axis.XP.rotation(spike.lean));
        int parts = 4;
        for (int i = 0; i < parts; i++) {
            float low = (float) i / parts, high = (float) (i + 1) / parts;
            float wideLow = spike.width / 2 * (1 - low * 0.9F), wideHigh = i == parts - 1 ? 0.005F : spike.width / 2 * (1 - high * 0.9F);
            // Bends forward like a claw
            float bendLow = low * low * spike.height * 0.22F, bendHigh = high * high * spike.height * 0.22F;
            for (int s = 0; s < 4; s++) {
                float a = Mth.HALF_PI * s + Mth.PI / 4, b = a + Mth.HALF_PI;
                float u = s * 0.25F;
                Vec3 p0 = new Vec3(Mth.cos(a) * wideLow, low * spike.height, Mth.sin(a) * wideLow + bendLow);
                Vec3 p1 = new Vec3(Mth.cos(b) * wideLow, low * spike.height, Mth.sin(b) * wideLow + bendLow);
                Vec3 p2 = new Vec3(Mth.cos(b) * wideHigh, high * spike.height, Mth.sin(b) * wideHigh + bendHigh);
                Vec3 p3 = new Vec3(Mth.cos(a) * wideHigh, high * spike.height, Mth.sin(a) * wideHigh + bendHigh);
                float middle = a + Mth.PI / 4;
                Vec3 normal = new Vec3(Mth.cos(middle), 0.25, Mth.sin(middle)).normalize();
                vertex(pose, buffer, p0, u, 1 - low, normal, light, -1);
                vertex(pose, buffer, p1, u + 0.25F, 1 - low, normal, light, -1);
                vertex(pose, buffer, p2, u + 0.25F, 1 - high, normal, light, -1);
                vertex(pose, buffer, p3, u, 1 - high, normal, light, -1);
            }
        }
        pose.popPose();
    }

    /** A ring of glowing threads that runs over the ground. */
    private static void wave(SkillEffects.Pulse pulse, float time, float strength, PoseStack pose, Vec3 camera, VertexConsumer buffer) {
        int tick = Mth.floor(time);
        if (time <= 0 || tick + 1 >= pulse.ground.size()) return;
        double radius = time * SkillEffects.Pulse.SPEED;
        float alpha = strength * (float) Mth.clamp((pulse.radius - radius) / 6, 0, 1);
        if (alpha <= 0) return;
        int colour = FastColor.ARGB32.color(Math.round(255 * alpha), 0xFFFFFF);
        float[] before = pulse.ground.get(tick), after = pulse.ground.get(tick + 1);
        float part = time - tick;
        // As many pictures around as keep their proportions
        float around = Math.max(1, Math.round(Mth.TWO_PI * radius / (2 * WAVE_HEIGHT)));
        pose.pushPose();
        pose.translate(pulse.middle.x - camera.x, -camera.y, pulse.middle.z - camera.z);
        for (int i = 0; i < SkillEffects.Pulse.SIDES; i++) {
            int next = (i + 1) % SkillEffects.Pulse.SIDES;
            float a = SkillEffects.Pulse.angle(i), b = SkillEffects.Pulse.angle(i + 1);
            float yA = Mth.lerp(part, before[i], after[i]) + 0.03F, yB = Mth.lerp(part, before[next], after[next]) + 0.03F;
            float u0 = around * i / SkillEffects.Pulse.SIDES, u1 = around * (i + 1) / SkillEffects.Pulse.SIDES;
            Vec3 p0 = new Vec3(Mth.cos(a) * radius, yA, Mth.sin(a) * radius), p1 = new Vec3(Mth.cos(b) * radius, yB, Mth.sin(b) * radius);
            // Leans back a little, away from where it runs
            double lean = 0.15 / Math.max(1, radius);
            vertex(pose, buffer, p0, u0, 1, UP, LightTexture.FULL_BRIGHT, colour);
            vertex(pose, buffer, p1, u1, 1, UP, LightTexture.FULL_BRIGHT, colour);
            vertex(pose, buffer, p1.multiply(1 - lean, 1, 1 - lean).add(0, WAVE_HEIGHT, 0), u1, 0, UP, LightTexture.FULL_BRIGHT, colour);
            vertex(pose, buffer, p0.multiply(1 - lean, 1, 1 - lean).add(0, WAVE_HEIGHT, 0), u0, 0, UP, LightTexture.FULL_BRIGHT, colour);
        }
        pose.popPose();
    }

    static void vertex(PoseStack pose, VertexConsumer buffer, Vec3 at, float u, float v, Vec3 normal, int light, int colour) {
        buffer.addVertex(pose.last(), (float) at.x, (float) at.y, (float) at.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose.last(), (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
