package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * While a hunger burst builds up, flesh creeps over the body in a wave from the arms and the head down to the feet.
 * Curled tentacles break out of it, writhe and wander over the skin. After the blast it draws back the same way.
 */
final class BurstGrowth {
    /** Ticks the flesh needs to draw back. */
    private static final float FADE = 18;
    private static final int POINTS = 8;
    private static final int FULL_FRAME = 6, LAST_FRAME = 11;

    /** Parts of the body with their box in model units and the share of the time in which the wave runs over them. */
    enum Limb {
        HEAD(8, 0, 0, 4, 4, -8, 0, 0.05F, 0.4F), BODY(18, 0, 0, 4, 2, 0, 12, 0.2F, 0.7F),
        ARM(9, -1, 0, 2, 2, -2, 10, 0, 0.5F), LEG(11, 0, 0, 2, 2, 0, 12, 0.5F, 1);

        final int curls;
        final float x, z, halfWidth, halfDepth, top, bottom, from, to;

        Limb(int curls, float x, float z, float halfWidth, float halfDepth, float top, float bottom, float from, float to) {
            this.curls = curls;
            this.x = x;
            this.z = z;
            this.halfWidth = halfWidth;
            this.halfDepth = halfDepth;
            this.top = top;
            this.bottom = bottom;
            this.from = from;
            this.to = to;
        }

        /** How far the wave has come on this part, 0 to 1. */
        float wave(float progress) { return Mth.clamp((progress - from) / (to - from), 0, 1); }
    }

    /** One tentacle, rooted in the skin. Angles in radians, lengths in model units. */
    private record Curl(float angle, float drift, float height, float lean, float turn, float length, float size, float phase) {}

    private static final Map<Limb, List<Curl>> RIGHT = curls(11), LEFT = curls(23);

    /** A patch of chitin that a few tentacles look out of now and then, for a mutation of this level. */
    private record Den(Limb limb, int level, boolean left, float angle, float height) {}

    private static final Den[] DENS = {
            new Den(Limb.BODY, 1, false, -2.5F, 0.2F), new Den(Limb.BODY, 1, false, 1.57F, 0.33F), new Den(Limb.ARM, 1, false, 3.1F, 0.22F),
            new Den(Limb.BODY, 2, false, -0.75F, 0.62F), new Den(Limb.ARM, 2, true, 3F, 0.25F), new Den(Limb.HEAD, 2, false, 2.5F, 0.15F),
            new Den(Limb.LEG, 3, false, 3.3F, 0.22F), new Den(Limb.LEG, 3, true, -2.4F, 0.68F), new Den(Limb.ARM, 3, false, 3.2F, 0.75F)};
    /** Each patch stirs about this often, in ticks, and the tentacles stay out that long. */
    private static final int STIR_EVERY = 260, STIR_TICKS = 70;

    private static final class Growth {
        final int ticks;
        float age;
        /** Progress at the end, below 0 while it still grows. */
        float ended = -1;
        float fading;
        boolean exploded;

        Growth(int ticks) { this.ticks = ticks; }

        float progress(float partialTick) {
            // Covered a little before the blast
            return ended >= 0 ? ended : Math.min(1, (age + partialTick) / (ticks * 0.9F));
        }

        float fade(float partialTick) { return ended < 0 ? 0 : Math.min(1, (fading + partialTick) / FADE); }
    }

    /** By the id of the player. */
    private static final Map<Integer, Growth> GROWTHS = new HashMap<>();

    private BurstGrowth() {}

    private static Map<Limb, List<Curl>> curls(long seed) {
        RandomSource random = RandomSource.create(seed);
        Map<Limb, List<Curl>> all = new HashMap<>();
        for (Limb limb : Limb.values()) {
            List<Curl> curls = new ArrayList<>();
            for (int i = 0; i < limb.curls; i++) {
                // Spread evenly, then shifted a little: pure chance leaves bald spots
                float angle = (i * 2.4F + random.nextFloat() * 0.7F) % Mth.TWO_PI;
                float height = Mth.clamp((i + random.nextFloat()) / limb.curls, 0.03F, 0.95F);
                int side = random.nextBoolean() ? 1 : -1;
                curls.add(new Curl(angle, (random.nextBoolean() ? 1 : -1) * (0.012F + random.nextFloat() * 0.02F), height,
                        random.nextFloat() * Mth.TWO_PI, side * (2.4F + random.nextFloat() * 2.4F), 5 + random.nextFloat() * 5,
                        0.42F + random.nextFloat() * 0.3F, random.nextFloat() * Mth.TWO_PI));
            }
            all.put(limb, curls);
        }
        return all;
    }

    static void start(int player, int ticks) {
        GROWTHS.put(player, new Growth(ticks));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getId() == player) TentacleCamera.start(minecraft);
    }

    static void end(int player, boolean exploded) {
        Growth growth = GROWTHS.get(player);
        if (growth == null || growth.ended >= 0) return;
        growth.ended = exploded ? 1 : growth.progress(0);
        growth.exploded = exploded;
    }

    static void clear() { GROWTHS.clear(); }

    static void tick() {
        GROWTHS.values().removeIf(growth -> {
            growth.age++;
            // In case the word of the server never comes
            if (growth.ended < 0 && growth.age > growth.ticks + 20) growth.ended = 1;
            return growth.ended >= 0 && ++growth.fading > FADE;
        });
    }

    /** Whether the flesh has swallowed what grows on that part of the body. */
    static boolean hides(Player player, Limb limb) {
        Growth growth = GROWTHS.get(player.getId());
        return growth != null && limb.wave(growth.progress(0)) > 0.3F;
    }

    static boolean isOut(Player player) { return GROWTHS.containsKey(player.getId()); }

    static void render(MutationModels models, PlayerModel<?> body, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       AbstractClientPlayer player, float partialTick, int chitin) {
        Growth growth = GROWTHS.get(player.getId());
        if (growth == null) {
            stir(models, Limb.HEAD, false, body.head, pose, buffers, light, player, partialTick, chitin);
            stir(models, Limb.BODY, false, body.body, pose, buffers, light, player, partialTick, chitin);
            stir(models, Limb.ARM, false, body.rightArm, pose, buffers, light, player, partialTick, chitin);
            stir(models, Limb.ARM, true, body.leftArm, pose, buffers, light, player, partialTick, chitin);
            stir(models, Limb.LEG, false, body.rightLeg, pose, buffers, light, player, partialTick, chitin);
            stir(models, Limb.LEG, true, body.leftLeg, pose, buffers, light, player, partialTick, chitin);
            return;
        }
        String arm = player.getSkin().model() == PlayerSkin.Model.SLIM ? "slim_arm" : "arm";
        limb(models, growth, Limb.HEAD, body.head, "head", false, pose, buffers, light, overlay, partialTick);
        limb(models, growth, Limb.BODY, body.body, "body", false, pose, buffers, light, overlay, partialTick);
        limb(models, growth, Limb.ARM, body.rightArm, arm, false, pose, buffers, light, overlay, partialTick);
        limb(models, growth, Limb.ARM, body.leftArm, arm, true, pose, buffers, light, overlay, partialTick);
        limb(models, growth, Limb.LEG, body.rightLeg, "leg", false, pose, buffers, light, overlay, partialTick);
        limb(models, growth, Limb.LEG, body.leftLeg, "leg", true, pose, buffers, light, overlay, partialTick);
    }

    /** The arm in first person. */
    static void renderArm(MutationModels models, ModelPart part, boolean mirror, String arm, PoseStack pose, MultiBufferSource buffers, int light,
                          Player player, float partialTick, int chitin) {
        Growth growth = GROWTHS.get(player.getId());
        if (growth == null) stir(models, Limb.ARM, mirror, part, pose, buffers, light, player, partialTick, chitin);
        else limb(models, growth, Limb.ARM, part, arm, mirror, pose, buffers, light, OverlayTexture.NO_OVERLAY, partialTick);
    }

    /** Now and then a few tentacles push out of the chitin, feel around and slip back. Everyone sees the same, it only depends on the time. */
    private static void stir(MutationModels models, Limb limb, boolean mirror, ModelPart on, PoseStack pose, MultiBufferSource buffers, int light,
                             Player player, float partialTick, int chitin) {
        List<List<Vec3>> paths = new ArrayList<>();
        List<Float> reaches = new ArrayList<>(), sizes = new ArrayList<>();
        for (int i = 0; i < DENS.length; i++) {
            Den den = DENS[i];
            if (den.limb != limb || den.left != mirror || den.level > chitin) continue;
            // By the clock of the world, the age of a player differs from client to client
            long clock = player.level().getGameTime() + i * 97L + Math.floorMod(player.getUUID().hashCode(), STIR_EVERY);
            long turn = clock / STIR_EVERY;
            float time = clock % STIR_EVERY + partialTick;
            if (time >= STIR_TICKS) continue;
            RandomSource random = RandomSource.create(turn * 31 + i * 1_299_709L + player.getUUID().getLeastSignificantBits());
            random.nextFloat();
            // Not every time, that would look like clockwork
            if (random.nextFloat() > 0.65F) continue;
            int count = 2 + random.nextInt(3);
            for (int k = 0; k < count; k++) {
                Curl curl = new Curl(den.angle + (random.nextFloat() - 0.5F) * 0.7F, 0, Mth.clamp(den.height + (random.nextFloat() - 0.5F) * 0.16F, 0.02F, 0.98F),
                        random.nextFloat() * Mth.TWO_PI, (random.nextBoolean() ? 1 : -1) * (1.8F + random.nextFloat() * 2.2F), 5 + random.nextFloat() * 4,
                        0.4F + random.nextFloat() * 0.22F, random.nextFloat() * Mth.TWO_PI);
                float from = k * 6, out = Mth.clamp(Math.min((time - from) / 14, (STIR_TICKS - time) / 12), 0, 1);
                if (out <= 0.02F) continue;
                paths.add(path(limb, curl, time, 1));
                reaches.add(Mth.sin(out * Mth.HALF_PI));
                sizes.add(curl.size);
            }
        }
        if (paths.isEmpty()) return;
        pose.pushPose();
        on.translateAndRotate(pose);
        if (mirror) pose.scale(-1, 1, 1);
        draw(models, paths, reaches, sizes, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.BURST_TENTACLE_TEXTURE)), light, 1);
        pose.popPose();
    }

    private static void limb(MutationModels models, Growth growth, Limb limb, ModelPart on, String hull, boolean mirror, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay, float partialTick) {
        float covered = limb.wave(growth.progress(partialTick));
        // Draws back in the order in which it came. What was not finished simply shrinks again
        float fade = growth.fade(partialTick), gone = growth.exploded ? limb.wave(fade) : 0;
        if (!growth.exploded) covered *= 1 - fade;
        if (covered <= 0 || gone >= 1) return;

        pose.pushPose();
        on.translateAndRotate(pose);
        if (mirror) pose.scale(-1, 1, 1);
        float time = growth.age + partialTick;
        int frame = gone > 0 ? Math.min(LAST_FRAME, FULL_FRAME + Mth.floor(gone * (LAST_FRAME - FULL_FRAME + 1))) : Mth.ceil(covered * FULL_FRAME);
        ModelPart flesh = models.flesh.getChild(hull);
        flesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.FLESH_TEXTURES[frame])), light, overlay);
        // The veins under it glow in quick beats, brighter towards the blast
        float beat = 0.45F + 0.55F * Mth.square(Mth.sin(time * 0.32F - limb.from * 4));
        flesh.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(MutationModels.FLESH_GLOW_TEXTURES[frame])), light, overlay,
                FastColor.ARGB32.color(Math.round(255 * beat * (0.5F + 0.5F * growth.progress(partialTick))), 0xFFFFFF));

        List<List<Vec3>> paths = new ArrayList<>();
        List<Float> reaches = new ArrayList<>(), sizes = new ArrayList<>();
        for (Curl curl : (mirror ? LEFT : RIGHT).get(limb)) {
            // Breaks out as soon as the wave has passed its root
            float out = Mth.clamp((covered * 1.3F - curl.height) * 4, 0, 1) * (1 - Mth.clamp((gone * 1.3F - curl.height) * 4, 0, 1));
            if (out <= 0.02F) continue;
            paths.add(path(limb, curl, time, growth.exploded ? 1 + 0.7F * (1 - fade) : 1));
            reaches.add(out);
            sizes.add(curl.size);
        }
        draw(models, paths, reaches, sizes, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.BURST_TENTACLE_TEXTURE)), light, 1);
        // Only some of them glow, the rest stays dark against the veins
        draw(models, paths, reaches, sizes, pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(MutationModels.BURST_TENTACLE_GLOW_TEXTURE)), light, 3);
        pose.popPose();
    }

    private static void draw(MutationModels models, List<List<Vec3>> paths, List<Float> reaches, List<Float> sizes, PoseStack pose,
                             VertexConsumer buffer, int light, int every) {
        for (int i = 0; i < paths.size(); i += every) {
            TentacleRenderer.draw(models, paths.get(i), reaches.get(i), pose, Vec3.ZERO, buffer, light, sizes.get(i));
        }
    }

    /** Leaves the skin straight and bends over more and more, so that it ends as a hook or dives back in as a loop. */
    private static List<Vec3> path(Limb limb, Curl curl, float time, float stretch) {
        // The root itself wanders around the limb and up and down
        float angle = curl.angle + curl.drift * time + 0.12F * Mth.sin(time * 0.13F + curl.phase);
        float y = Mth.clamp(Mth.lerp(curl.height, limb.top, limb.bottom) + 1.1F * Mth.sin(time * 0.11F + curl.phase * 2), limb.top, limb.bottom);
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        float toSkin = 1 / Math.max(Math.abs(cos) / limb.halfWidth, Math.abs(sin) / limb.halfDepth);
        Vec3 at = new Vec3(limb.x + cos * toSkin, y, limb.z + sin * toSkin);
        // On top of the head and the shoulders they also grow upwards
        double up = limb == Limb.LEG ? 0 : Math.max(0, 1 - (y - limb.top) / 2.5) * 1.2;
        Vec3 out = new Vec3(cos / limb.halfWidth, 0, sin / limb.halfDepth).normalize().add(0, -up, 0).normalize();
        Vec3 side = Math.abs(out.y) > 0.95 ? new Vec3(1, 0, 0) : out.cross(new Vec3(0, 1, 0)).normalize();
        float lean = curl.lean + 0.35F * Mth.sin(time * 0.17F + curl.phase);
        Vec3 along = side.scale(Mth.cos(lean)).add(out.cross(side).scale(Mth.sin(lean)));

        List<Vec3> points = new ArrayList<>(POINTS + 1);
        float step = curl.length * stretch / POINTS;
        points.add(at.scale(1 / 16.0));
        for (int i = 0; i < POINTS; i++) {
            float share = (float) i / POINTS;
            float bend = curl.turn * (share * share * 0.5F + share * 0.5F) - Math.signum(curl.turn) * 0.35F
                    + 0.55F * share * Mth.sin(time * 0.38F + curl.phase - share * 4);
            at = at.add(out.scale(Mth.cos(bend) * step)).add(along.scale(Mth.sin(bend) * step));
            points.add(at.scale(1 / 16.0));
        }
        return points;
    }
}
