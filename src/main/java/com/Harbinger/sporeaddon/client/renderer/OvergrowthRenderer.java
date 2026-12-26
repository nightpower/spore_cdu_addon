package com.Harbinger.sporeaddon.client.renderer;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.MachineInfection;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/** Draws the flesh that has grown over Create's machines: a skin over the shape of the block, thicker with time. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class OvergrowthRenderer {
    private static final int SEARCH_TICKS = 20, CHUNKS = 5;
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[3];
    private static final List<KineticBlockEntity> OVERGROWN = new ArrayList<>();

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/block/overgrowth_" + i + ".png");
        }
    }

    private OvergrowthRenderer() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            OVERGROWN.clear();
            return;
        }
        if (minecraft.player.tickCount % SEARCH_TICKS != 0) return;
        OVERGROWN.clear();
        ChunkPos center = minecraft.player.chunkPosition();
        for (int x = -CHUNKS; x <= CHUNKS; x++) {
            for (int z = -CHUNKS; z <= CHUNKS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(center.x + x, center.z + z);
                if (chunk == null) continue;
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof KineticBlockEntity machine && MachineInfection.overgrowth(machine) > 0) OVERGROWN.add(machine);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || OVERGROWN.isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float time = level.getGameTime() % 72000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (KineticBlockEntity machine : OVERGROWN) {
            int amount = MachineInfection.overgrowth(machine);
            BlockPos pos = machine.getBlockPos();
            if (machine.isRemoved() || amount == 0 || !event.getFrustum().isVisible(new AABB(pos).inflate(1))) continue;
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURES[amount >= MachineInfection.JAMMED ? 2 : amount >= 50 ? 1 : 0]));
            int light = lightAround(level, pos);
            float grown = amount / (float) MachineInfection.JAMMED, beat = heartbeat(time, pos, amount);
            double skin = 0.01 + 0.03 * grown + beat * (0.015 + 0.055 * grown);
            int shade = (int) (255 * (0.8F + 0.2F * beat));
            for (AABB box : machine.getBlockState().getShape(level, pos).toAabbs()) box(pose.last(), buffer, tight(box).inflate(skin), light, shade);
            pose.popPose();
        }
        for (ResourceLocation texture : TEXTURES) buffers.endBatch(RenderType.entityCutoutNoCull(texture));
    }

    /** Two short beats and a pause, from 0 to 1. The wave runs along the machines, and the more flesh, the faster the pulse. */
    private static float heartbeat(float time, BlockPos pos, int amount) {
        float period = amount >= MachineInfection.JAMMED ? 20 : amount >= 50 ? 30 : 45;
        float phase = Mth.positiveModulo((time - 2.5F * (pos.getX() + pos.getY() + pos.getZ())) / period, 1);
        return Math.max(bump(phase, 0.15F), 0.6F * bump(phase, 0.4F));
    }

    private static float bump(float phase, float at) {
        float distance = Math.abs(phase - at) / 0.14F;
        return distance >= 1 ? 0 : 0.5F + 0.5F * Mth.cos(distance * Mth.PI);
    }

    /** Inside a solid block it is always dark, so the light comes from the brightest side. */
    private static int lightAround(ClientLevel level, BlockPos pos) {
        int light = LevelRenderer.getLightColor(level, pos);
        int block = LightTexture.block(light), sky = LightTexture.sky(light);
        for (Direction side : Direction.values()) {
            int next = LevelRenderer.getLightColor(level, pos.relative(side));
            block = Math.max(block, LightTexture.block(next));
            sky = Math.max(sky, LightTexture.sky(next));
        }
        return LightTexture.pack(block, sky);
    }

    /** The outline of a shaft is one pixel wider than the shaft. */
    private static AABB tight(AABB box) {
        double thin = 6.5 / 16, pixel = 1 / 16.0;
        boolean x = box.getXsize() < thin, y = box.getYsize() < thin, z = box.getZsize() < thin;
        return (x ? 1 : 0) + (y ? 1 : 0) + (z ? 1 : 0) == 2 ? box.deflate(x ? pixel : 0, y ? pixel : 0, z ? pixel : 0) : box;
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, AABB box, int light, int shade) {
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ, x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        quad(pose, buffer, light, shade, Direction.NORTH, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(pose, buffer, light, shade, Direction.SOUTH, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        quad(pose, buffer, light, shade, Direction.WEST, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
        quad(pose, buffer, light, shade, Direction.EAST, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        quad(pose, buffer, light, shade, Direction.DOWN, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        quad(pose, buffer, light, shade, Direction.UP, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, int shade, Direction side, float... corners) {
        for (int i = 0; i < corners.length; i += 3) {
            float x = corners[i], y = corners[i + 1], z = corners[i + 2];
            // The texture lies on the world, so that flesh goes on from box to box
            float u = side.getAxis() == Direction.Axis.X ? z : x, v = side.getAxis() == Direction.Axis.Y ? z : 1 - y;
            buffer.addVertex(pose, x, y, z).setColor(shade, shade, shade, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }
}
