package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.AddonParticles;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.Bloom;
import com.Harbinger.sporeaddon.mutation.skill.Flowered;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The red spider lily on the back of a player and of the mobs it has taken over, and the spores around it. Texture: art/mandara.py. */
final class MandaraRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/mutation/mandara.png");
    private static final float ON_PLAYER = 0.56F, ON_MOB = 0.42F;
    private static final int FLORETS = 6, TENTACLES = 12, JOINTS = 8;
    private static final double SEEN_FROM = 64;
    /** Where the flower looks: backwards and a little up. Here y is up and z is behind. */
    private static final Vector3f AHEAD = new Vector3f(0, 0.38F, 0.92F).normalize(), SIDE = new Vector3f(1, 0, 0),
            OVER = new Vector3f(AHEAD).cross(SIDE).normalize();

    private MandaraRenderer() {}

    /** The pose is that of the whole player. */
    static void render(ModelPart body, PoseStack pose, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer player, float partialTick) {
        Bloom bloom = Mandara.bloom(player);
        if (bloom == null) return;
        double now = player.level().getGameTime() + partialTick;
        float size = bloom.size(now);
        if (size <= 0) return;
        boolean armored = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        float out = armored ? 1 : Mutations.has(player, Mutation.CHITIN) ? 0.5F * MutationModels.thickness(Mutations.level(player, Mutation.CHITIN)) : 0;
        pose.pushPose();
        body.translateAndRotate(pose);
        pose.translate(0, 4.5F / 16, (2 + out) / 16);
        // Models stand on their head
        pose.scale(1, -1, 1);
        flower(pose, buffers, light, overlay, bloom.openness(now), ON_PLAYER * size, 9, player.tickCount + partialTick);
        pose.popPose();
    }

    /** Spore's models have nothing in common, so it goes by the size of the mob: on the back, or on top of one that is longer than high. */
    private static void renderMob(LivingEntity mob, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        Flowered flowered = mob.getData(AddonAttachments.FLOWERED.get());
        float age = mob.level().getGameTime() - flowered.since() + partialTick;
        float open = Mth.clamp(age / 30, 0, 1), left = Mth.clamp((flowered.until() - mob.level().getGameTime() - partialTick) / 40, 0, 1);
        float width = mob.getBbWidth(), height = mob.getBbHeight();
        boolean flat = height < width * 1.25F;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot)));
        tentacles(mob, pose, buffers, light, age, left, width, height, flat);
        if (flat) {
            pose.translate(0, height * 0.85F, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-60));
        } else {
            pose.translate(0, height * 0.66F, width * 0.24F);
        }
        float size = ON_MOB * Mth.clamp(Math.min(width / 0.6F, height / 1.9F), 0.6F, 2);
        flower(pose, buffers, light, LivingEntityRenderer.getOverlayCoords(mob, 0), open * (0.35F + 0.65F * left), size * Mth.clamp(age / 8, 0, 1), 6,
                mob.tickCount + partialTick);
        pose.popPose();
    }

    /** They break out all over the body while the flower takes root, each mob has them in other places, and go back in when it withers. */
    private static void tentacles(LivingEntity mob, PoseStack pose, MultiBufferSource buffers, int light, float age, float left, float width, float height,
                                  boolean flat) {
        MutationModels models = MutationModels.baked;
        if (models == null) return;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.BURST_TENTACLE_TEXTURE));
        RandomSource random = RandomSource.create(mob.getUUID().getLeastSignificantBits());
        float scale = Mth.clamp(Math.min(width / 0.6F, height / 1.9F), 0.6F, 2.5F);
        for (int i = 0; i < TENTACLES; i++) {
            // All numbers are drawn first, so that one tentacle does not change the next
            float turn = (i + random.nextFloat() * 0.9F) * Mth.TWO_PI / TENTACLES, place = random.nextFloat(), start = random.nextFloat() * 22;
            float length = (0.55F + 0.4F * random.nextFloat()) * scale, hook = (random.nextBoolean() ? 1 : -1) * (1.2F + 1.6F * random.nextFloat());
            float lean = random.nextFloat() * Mth.TWO_PI, phase = random.nextFloat() * Mth.TWO_PI, size = 0.45F + 0.2F * random.nextFloat();
            float time = age - start;
            if (time <= 0) continue;
            // Shoots out too far and settles
            float out = Mth.clamp(time / 9, 0, 1), reach = out * left;
            if (reach < 0.03F) continue;
            float stretch = 1 + 0.45F * Mth.sin(out * Mth.PI) + 0.06F * Mth.sin(age * 0.15F + phase);

            double x = Mth.cos(turn) * width * (flat ? 0.34 : 0.4), z = Mth.sin(turn) * width * (flat ? 0.34 : 0.2);
            double y = height * (flat ? 0.45 + 0.35 * place : 0.2 + 0.68 * place);
            Vec3 away = new Vec3(Mth.cos(turn), 0.25 + 0.3 * place, Mth.sin(turn)).normalize(), side = away.cross(new Vec3(0, 1, 0)).normalize();
            float tilt = lean + 0.4F * Mth.sin(age * 0.11F + phase);
            Vec3 along = side.scale(Mth.cos(tilt)).add(away.cross(side).scale(Mth.sin(tilt))), at = new Vec3(x, y, z);
            List<Vec3> points = new ArrayList<>();
            points.add(at);
            for (int j = 0; j < JOINTS; j++) {
                float share = (float) j / JOINTS;
                float bend = hook * share * (0.5F + 0.5F * share) + 0.5F * share * Mth.sin(age * 0.3F + phase - share * 4);
                at = at.add(away.scale(Mth.cos(bend)).add(along.scale(Mth.sin(bend))).scale(length * stretch / JOINTS));
                points.add(at);
            }
            TentacleRenderer.draw(models, points, reach, pose, Vec3.ZERO, buffer, light, size * Mth.sqrt(scale));
        }
    }

    /** A ball of six small lilies with long thin stamens. {@code open}: 0 is a bud, 1 the open flower. */
    private static void flower(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float open, float size, int pieces, float age) {
        pose.pushPose();
        pose.scale(size / 16, size / 16, size / 16);
        Brush brush = new Brush(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
        // It opens like something alive: a little too far, then back
        float t = open + 0.06F * Mth.sin(open * Mth.PI);

        brush.lump();
        Vector3f tip = new Vector3f(AHEAD).mul(3);
        for (Vector3f side : new Vector3f[]{SIDE, OVER}) {
            brush.quad(new Vector3f(side).mul(-1.1F), new Vector3f(side).mul(1.1F), new Vector3f(side).mul(1.1F).add(tip), new Vector3f(side).mul(-1.1F).add(tip),
                    16, 0, 20, 6);
        }
        Vector3f below = new Vector3f(AHEAD).mul(2.5F);
        for (int i = 0; i < 5; i++) {
            brush.ribbon(below, AHEAD, around(SIDE, OVER, i * Mth.TWO_PI / 5), k -> 25 + 70 * t, 6, 3.4F, 40, 47, 14, 3, new Vector3f());
        }
        float tilt = (12 + 58 * t) * Mth.DEG_TO_RAD;
        for (int i = 0; i < FLORETS; i++) {
            float turn = i * Mth.TWO_PI / FLORETS;
            Vector3f ahead = new Vector3f(AHEAD).mul(Mth.cos(tilt)).add(around(SIDE, OVER, turn).mul(Mth.sin(tilt))).normalize();
            floret(brush, tip, ahead, turn, t, pieces, age + i * 23);
        }
        pose.popPose();
    }

    /** Six narrow petals that curl back, and six stamens that bend forward again. */
    private static void floret(Brush brush, Vector3f from, Vector3f ahead, float spin, float t, int pieces, float age) {
        Vector3f a = across(ahead), b = new Vector3f(ahead).cross(a);
        for (int i = 0; i < 6; i++) {
            float curl = 190 * (1 + 0.03F * t * Mth.sin(age * 0.08F + i * 2.1F));
            brush.ribbon(from, ahead, around(a, b, spin + i * Mth.TWO_PI / 6), k -> 4 + t * (8 + curl * (float) Math.pow(k, 1.5)),
                    8 + 7.5F * t, 3.5F + 0.1F * t, 0, 8, 32, pieces, new Vector3f());
        }
        if (t < 0.05F) return;
        // The stamens look more the way the whole flower does than the petals
        Vector3f lift = new Vector3f(AHEAD).mul(0.8F).add(0, 0.22F, 0).add(ahead).normalize(), c = across(lift), d = new Vector3f(lift).cross(c);
        for (int i = 0; i < 6; i++) {
            float sway = 4 * t * Mth.sin(age * 0.07F + i * 1.9F);
            Vector3f end = new Vector3f();
            Vector3f way = brush.ribbon(from, lift, around(c, d, spin + 0.5F + i * Mth.TWO_PI / 6), k -> 4 + t * (66 - 88 * k) + sway * k,
                    19 * (0.45F + 0.55F * t), 0.45F, 52, 53, 32, Math.max(4, pieces - 2), end);
            Vector3f back = new Vector3f(way).mul(-0.5F).add(end), front = new Vector3f(way).mul(1.1F).add(end);
            for (Vector3f side : new Vector3f[]{c, d}) {
                Vector3f half = new Vector3f(side).mul(0.45F);
                brush.quad(new Vector3f(back).sub(half), new Vector3f(back).add(half), new Vector3f(front).add(half), new Vector3f(front).sub(half), 56, 0, 59, 3);
            }
        }
    }

    private static Vector3f around(Vector3f a, Vector3f b, float turn) { return new Vector3f(a).mul(Mth.cos(turn)).add(new Vector3f(b).mul(Mth.sin(turn))); }

    /** Any direction at a right angle to this one. */
    private static Vector3f across(Vector3f way) {
        return new Vector3f(way).cross(Math.abs(way.z) < 0.9F ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0)).normalize();
    }

    private interface Angle { float at(float way); }

    /** Draws in units of a sixteenth of a block, on a sheet of 64 by 32. */
    private record Brush(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay) {
        /** A strip that starts in the direction {@code ahead} and bends towards {@code out} by {@code angle} degrees. Returns its last direction. */
        Vector3f ribbon(Vector3f from, Vector3f ahead, Vector3f out, Angle angle, float length, float width, int u0, int u1, int v, int pieces, Vector3f end) {
            Vector3f half = new Vector3f(ahead).cross(out).mul(width / 2), at = new Vector3f(from), way = new Vector3f(ahead);
            for (int i = 0; i < pieces; i++) {
                float bend = angle.at((float) i / pieces) * Mth.DEG_TO_RAD;
                way = new Vector3f(ahead).mul(Mth.cos(bend)).add(new Vector3f(out).mul(Mth.sin(bend)));
                Vector3f next = new Vector3f(way).mul(length / pieces).add(at);
                quad(new Vector3f(at).sub(half), new Vector3f(at).add(half), new Vector3f(next).add(half), new Vector3f(next).sub(half),
                        u0, (float) v * i / pieces, u1, (float) v * (i + 1) / pieces);
                at = next;
            }
            end.set(at);
            return way;
        }

        /** The flesh it grows from, half sunk into the back. */
        void lump() {
            float r = 3, front = 1, back = -1.5F;
            Vector3f a = new Vector3f(-r, r, front), b = new Vector3f(r, r, front), c = new Vector3f(r, -r, front), d = new Vector3f(-r, -r, front);
            quad(a, b, c, d, 24, 0, 36, 12);
            Vector3f[] edge = {a, b, c, d};
            for (int i = 0; i < 4; i++) {
                Vector3f one = edge[i], two = edge[(i + 1) % 4];
                quad(one, two, new Vector3f(two.x, two.y, back), new Vector3f(one.x, one.y, back), 24, 0, 36, 3);
            }
        }

        void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float v0, float u1, float v1) {
            // Seen from both sides, so the shade is painted on and the light comes from above for all of it
            Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
            float length = normal.length();
            int shade = length < 1.0E-5F ? 255 : (int) (255 * (0.68F + 0.32F * Math.abs(normal.dot(0.25F, 0.72F, 0.65F) / length)));
            vertex(a, u0, v0, shade);
            vertex(b, u1, v0, shade);
            vertex(c, u1, v1, shade);
            vertex(d, u0, v1, shade);
        }

        private void vertex(Vector3f at, float u, float v, int shade) {
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(shade, shade, shade, 255).setUv(u / 64, v / 32).setOverlay(overlay).setLight(light)
                    .setNormal(pose, 0, 1, 0);
        }
    }

    // ---- The spores ----

    /** They hang in the air as far as they reach, but not right before the eyes. */
    private static void spores(AbstractClientPlayer player, Bloom bloom, Vec3 camera) {
        RandomSource random = player.getRandom();
        double now = player.level().getGameTime();
        if (!bloom.open()) {
            if (random.nextInt(3) == 0) {
                Vec3 behind = Vec3.directionFromRotation(0, player.yBodyRot).scale(-0.45);
                player.level().addParticle(AddonParticles.MANDARA.get(), player.getX() + behind.x, player.getY(0.72), player.getZ() + behind.z,
                        behind.x * 0.1, 0.02, behind.z * 0.1);
            }
            return;
        }
        double radius = Mandara.radius(bloom.level()) * Math.min(1, 0.15 + (now - bloom.full()) / 30);
        int count = Math.max(2, (int) (radius * radius / 9));
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, away = Math.sqrt(random.nextDouble()) * radius;
            Vec3 at = new Vec3(player.getX() + Math.cos(angle) * away, player.getY() + 0.1 + random.nextDouble() * 2.9, player.getZ() + Math.sin(angle) * away);
            if (at.distanceToSqr(camera) < 2.2) continue;
            player.level().addParticle(AddonParticles.MANDARA.get(), at.x, at.y, at.z, Math.cos(angle) * 0.012, 0.004, Math.sin(angle) * 0.012);
        }
    }

    @EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.isPaused()) return;
            Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
            for (Player player : minecraft.level.players()) {
                Bloom bloom = Mandara.bloom(player);
                if (bloom != null && !bloom.isOver(minecraft.level.getGameTime()) && player instanceof AbstractClientPlayer client
                        && player.distanceToSqr(camera) < SEEN_FROM * SEEN_FROM) spores(client, bloom, camera);
            }
        }

        @SubscribeEvent
        public static void onMob(RenderLivingEvent.Post<?, ?> event) {
            LivingEntity mob = event.getEntity();
            if (Mandara.isFlowered(mob) && !mob.isInvisible()) {
                renderMob(mob, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getPartialTick());
            }
        }
    }

    @EventBusSubscriber(modid = SporeAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void registerParticles(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(AddonParticles.MANDARA.get(), MandaraParticle.Provider::new);
        }
    }
}
