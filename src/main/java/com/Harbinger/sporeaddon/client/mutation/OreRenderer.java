package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.List;

/** Draws the hand of roots, the growths it leaves on a wall, the impulse in infected ground and the ore behind it all. */
final class OreRenderer {
    private static final ResourceLocation MARK = SkillRenderer.texture("ore_mark"), VEIN = SkillRenderer.texture("ore_vein");
    private static final int FINGERS = 7, JOINTS = 6;

    /** Like the glowing entity type, but seen through everything. */
    private static final class Types extends RenderStateShard {
        static final RenderType ORE = through("ore", TextureAtlas.LOCATION_BLOCKS), FRAME = through("ore_frame", MARK);

        private Types() { super("", () -> {}, () -> {}); }

        private static RenderType through(String name, ResourceLocation texture) {
            return RenderType.create("sporeaddon_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                    RenderType.CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).setOverlayState(OVERLAY)
                            .createCompositeState(false));
        }
    }

    private OreRenderer() {}

    static void render(RenderLevelStageEvent event, ClientLevel level) {
        if (OreScans.SCANS.isEmpty()) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (OreScans.Scan scan : OreScans.SCANS) {
            growths(scan, level, partialTick, pose, camera, buffers);
            glow(scan, partialTick, pose, camera, buffers.getBuffer(RenderType.entityTranslucentEmissive(VEIN)));
        }
        // Everything so far has to lie below the ore
        buffers.endBatch();
        for (OreScans.Scan scan : OreScans.SCANS) if (scan.own) ores(scan, level, partialTick, pose, camera, buffers);
    }

    // ---- The wall ----

    private static void growths(OreScans.Scan scan, ClientLevel level, float partialTick, PoseStack pose, Vec3 camera, MultiBufferSource buffers) {
        float time = scan.age + partialTick, left = scan.left(partialTick);
        if (left <= 0 || Vec3.atCenterOf(scan.at).distanceToSqr(camera) > 64 * 64) return;
        for (OreScans.Bud bud : scan.buds) {
            float since = scan.since(bud.delay(), partialTick);
            if (since <= 0 || !OreScans.isSurface(level, bud.wall(), scan.face)) continue;
            float out = Math.min(1, since / 7);
            // Springs up too far, then breathes
            float size = bud.size() * left * out * (1 + 0.35F * Mth.sin(out * Mth.PI) + 0.05F * Mth.sin(time * 0.15F + bud.yaw()));
            pose.pushPose();
            if (out < 1 && scan.isDrawnIn()) {
                // Dragged along towards the place the hand has touched
                Vec3 way = Vec3.atLowerCornerOf(scan.at.subtract(bud.wall()));
                way = way.scale((1 - out) * Math.min(1, 1.2 / Math.max(0.01, way.length())));
                pose.translate(way.x, way.y, way.z);
            }
            onto(pose, bud.wall(), scan.face, camera);
            pose.translate(bud.x(), 0, bud.z());
            pose.mulPose(Axis.YP.rotationDegrees(bud.yaw()));
            pose.scale(size, size, size);
            pose.translate(-0.5, 0, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(bud.state(), pose, buffers, light(level, bud.wall().relative(scan.face), since),
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        if (!OreScans.isSurface(level, scan.at, scan.face) || MutationModels.baked == null) return;
        pose.pushPose();
        onto(pose, scan.at, scan.face, camera);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.BURST_TENTACLE_TEXTURE));
        for (OreScans.Root root : scan.roots) {
            float since = scan.since(0, partialTick), reach = OreScans.reach(root, since) * left;
            if (reach <= 0.01F) continue;
            List<Vec3> way = root.way(), points = new ArrayList<>(way.size());
            for (int i = 0; i < way.size(); i++) {
                Vec3 at = way.get(i), along = way.get(Math.min(i + 1, way.size() - 1)).subtract(way.get(Math.max(i - 1, 0)));
                // Winds from side to side without ever leaving the wall
                Vec3 beside = new Vec3(-along.z, 0, along.x).normalize();
                points.add(at.add(beside.scale(0.07 * Math.min(1, i / 4.0) * Mth.sin(time * 0.16F + root.phase() - i * 0.6F))));
            }
            TentacleRenderer.draw(MutationModels.baked, points, reach, pose, Vec3.ZERO, buffer, light(level, scan.at.relative(scan.face), since), 0.5F);
        }
        pose.popPose();
    }

    /** The middle of the side, with up pointing away from it. */
    private static void onto(PoseStack pose, BlockPos wall, Direction face, Vec3 camera) {
        pose.translate(wall.getX() + 0.5 + face.getStepX() * 0.5 - camera.x, wall.getY() + 0.5 + face.getStepY() * 0.5 - camera.y,
                wall.getZ() + 0.5 + face.getStepZ() * 0.5 - camera.z);
        pose.mulPose(face.getRotation());
    }

    /** They shine a little themselves, most of all when they have just come out. */
    private static int light(ClientLevel level, BlockPos pos, float since) {
        int light = LevelRenderer.getLightColor(level, pos), own = Math.round(6 + 8 * Math.max(0, 1 - since / 25));
        return LightTexture.pack(Math.max(LightTexture.block(light), own), LightTexture.sky(light));
    }

    /** The impulse: threads that light up on every side it passes. */
    private static void glow(OreScans.Scan scan, float partialTick, PoseStack pose, Vec3 camera, VertexConsumer buffer) {
        for (OreScans.Glow glow : scan.glows) {
            float since = (scan.age - glow.from() + partialTick) / OreScans.GLOW;
            float alpha = since < 0.15F ? since / 0.15F : 1 - Mth.square((since - 0.15F) / 0.85F);
            if (alpha <= 0) continue;
            for (Direction side : Direction.values()) {
                if ((glow.sides() & 1 << side.ordinal()) == 0) continue;
                pose.pushPose();
                onto(pose, glow.pos(), side, camera);
                square(pose, buffer, 0.5, 0.012, FastColor.ARGB32.color(Math.round(255 * Math.min(1, alpha)), 0xFFFFFF));
                pose.popPose();
            }
        }
    }

    private static void square(PoseStack pose, VertexConsumer buffer, double half, double up, int colour) {
        Vec3 normal = new Vec3(0, 1, 0);
        SkillRenderer.vertex(pose, buffer, new Vec3(-half, up, -half), 0, 0, normal, LightTexture.FULL_BRIGHT, colour);
        SkillRenderer.vertex(pose, buffer, new Vec3(-half, up, half), 0, 1, normal, LightTexture.FULL_BRIGHT, colour);
        SkillRenderer.vertex(pose, buffer, new Vec3(half, up, half), 1, 1, normal, LightTexture.FULL_BRIGHT, colour);
        SkillRenderer.vertex(pose, buffer, new Vec3(half, up, -half), 1, 0, normal, LightTexture.FULL_BRIGHT, colour);
    }

    // ---- The ore ----

    /** The ore itself seen through the rock, in a cage of threads. */
    private static void ores(OreScans.Scan scan, ClientLevel level, float partialTick, PoseStack pose, Vec3 camera, MultiBufferSource.BufferSource buffers) {
        float time = scan.age + partialTick, left = scan.left(partialTick);
        RandomSource random = RandomSource.create();
        // One after the other, because the furthest ones have to be below
        List<OreScans.Ore> ores = OreScans.visible(camera, scan);
        for (int pass = 0; pass < 2; pass++) {
            RenderType type = pass == 0 ? Types.ORE : Types.FRAME;
            VertexConsumer buffer = buffers.getBuffer(type);
            for (OreScans.Ore ore : ores) {
                BlockState state = level.getBlockState(ore.pos());
                // Mined meanwhile
                if (!OreSense.isOre(state) || scan.since(ore.from(), partialTick) <= 0) continue;
                float in = Mth.clamp(scan.since(ore.from(), partialTick) / 6, 0, 1), beat = MutationLayer.heartbeat(time - ore.from());
                float size = in * (1 + 0.4F * Mth.sin(in * Mth.PI)) * (0.9F + 0.06F * beat);
                float alpha = left * in * (pass == 0 ? 0.72F + 0.28F * beat : 0.9F);
                pose.pushPose();
                pose.translate(ore.pos().getX() + 0.5 - camera.x, ore.pos().getY() + 0.5 - camera.y, ore.pos().getZ() + 0.5 - camera.z);
                pose.scale(size, size, size);
                if (pass == 0) {
                    pose.translate(-0.5, -0.5, -0.5);
                    block(state, ore.pos(), random, pose, buffer, alpha);
                } else {
                    for (Direction side : Direction.values()) {
                        pose.pushPose();
                        pose.mulPose(side.getRotation());
                        square(pose, buffer, 0.53, 0.53, FastColor.ARGB32.color(Math.round(255 * alpha), 0xFFFFFF));
                        pose.popPose();
                    }
                }
                pose.popPose();
            }
            buffers.endBatch(type);
        }
    }

    private static void block(BlockState state, BlockPos pos, RandomSource random, PoseStack pose, VertexConsumer buffer, float alpha) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        for (int i = 0; i <= 6; i++) {
            random.setSeed(state.getSeed(pos));
            for (BakedQuad quad : model.getQuads(state, i == 6 ? null : Direction.values()[i], random, ModelData.EMPTY, null)) {
                buffer.putBulkData(pose.last(), quad, 1, 1, 1, alpha, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    // ---- The hand ----

    /** The pose is that of the right arm, in blocks: the hand ends 10/16 below its joint. */
    static void hand(MutationModels models, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Player player, float grown, float partialTick) {
        float age = player.tickCount + partialTick, pressed = OreScans.pressed(player, partialTick);
        var arm = models.cleaver.getChild("arm");
        arm.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.CLEAVER_TEXTURE)), light, overlay);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationModels.BURST_TENTACLE_TEXTURE));
        for (int i = 0; i < FINGERS; i++) {
            float turn = i * Mth.TWO_PI / FINGERS + 0.3F, phase = i * 1.7F;
            Vec3 away = new Vec3(Mth.cos(turn), 0, Mth.sin(turn)), at = new Vec3(-1 / 16.0, 9.4 / 16, 0).add(away.scale(1.5 / 16));
            float length = (0.36F + 0.07F * Mth.sin(i * 2.6F)) * grown * (1 + 0.5F * pressed);
            List<Vec3> points = new ArrayList<>();
            points.add(at);
            for (int j = 0; j < JOINTS; j++) {
                float share = (float) j / JOINTS;
                // Hangs in a loose fist, and spreads flat on what it touches
                float bend = Mth.lerp(pressed, 0.55F - 1.1F * share, 0.5F + 1.3F * share) + 0.3F * share * Mth.sin(age * 0.13F + phase - share * 2);
                at = at.add(new Vec3(0, Mth.cos(bend), 0).add(away.scale(Mth.sin(bend))).scale(length / JOINTS));
                points.add(at);
            }
            TentacleRenderer.draw(models, points, grown, pose, Vec3.ZERO, buffer, light, 0.3F);
        }
        // Spore's own growths on the back of the hand and the forearm: x, y, z, turn around the arm, size
        float[][] spots = {{-3.3F, 5, 0.6F, 90, 0.34F}, {-3.3F, 8, -0.9F, 90, 0.26F}, {-1.4F, 4, -2.3F, 0, 0.3F}, {-0.2F, 7, -2.3F, 0, 0.24F}, {-1.2F, 6.5F, 2.3F, 180, 0.3F}};
        String[] names = {"growths_big", "growth_mycelium", "growth_mycelium", "growths_big", "growth_mycelium"};
        for (int i = 0; i < spots.length; i++) {
            float[] spot = spots[i];
            float size = spot[4] * grown * (1 + 0.06F * Mth.sin(age * 0.12F + i * 2) + 0.35F * pressed);
            pose.pushPose();
            pose.translate(spot[0] / 16, spot[1] / 16, spot[2] / 16);
            pose.mulPose(Axis.YP.rotationDegrees(spot[3]));
            // Up is away from the skin
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(size, size, size);
            pose.translate(-0.5, 0, -0.5);
            BlockState state = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("spore", names[i])).orElse(Blocks.AIR).defaultBlockState();
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }
}
