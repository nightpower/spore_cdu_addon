package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The shell of overlapping scutes around a player, from the outside and from the inside. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class CocoonRenderer {
    private static final ResourceLocation TEXTURE = SkillRenderer.texture("cocoon"), GLOW = SkillRenderer.texture("cocoon_glow");
    private static final ResourceLocation VIEW = gui("cocoon"), VIEW_GLOW = gui("cocoon_glow");
    private static final int VIEW_WIDTH = 480, VIEW_HEIGHT = 270;

    /** The egg, in blocks above the feet. */
    private static final float BOTTOM = -0.06F, TOP = 2.22F, WIDE = 0.76F;
    private static final int ROWS = 7, AROUND = 9, ACROSS = 4, DOWN = 5;
    private static final float THICK = 0.07F;

    private record Corner(Vec3 at, float u, float v, Vec3 normal, int shade) {}

    /** One scute. {@code hinge} is the middle of its upper edge, {@code out} points away from the player. */
    private record Scute(int row, Vec3 hinge, Vec3 middle, Vec3 out, Vec3 side, List<Corner> face, List<Corner> rim) {}

    private static final List<Scute> SCUTES = build();

    private CocoonRenderer() {}

    private static ResourceLocation gui(String name) { return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/" + name + ".png"); }

    private static float radius(float height) {
        float u = Math.abs(Mth.clamp((height - (BOTTOM + TOP) / 2) / ((TOP - BOTTOM) / 2), -1, 1));
        return WIDE * Mth.sqrt(Math.max(0, 1 - (float) Math.pow(u, 2.6)));
    }

    private static List<Scute> build() {
        List<Scute> scutes = new ArrayList<>();
        float rowHeight = (TOP - BOTTOM) / ROWS;
        for (int row = 0; row < ROWS; row++) {
            float top = TOP - (ROWS - 1 - row) * rowHeight, height = Math.min(rowHeight * 1.75F, top - BOTTOM);
            for (int i = 0; i < AROUND; i++) {
                float angle = Mth.TWO_PI * (i + 0.5F * (row % 2)) / AROUND;
                scutes.add(scute(row, angle, top, height, (i * 5 + row * 3) % 4));
            }
        }
        return scutes;
    }

    private static Scute scute(int row, float angle, float top, float height, int picture) {
        Vec3[][] grid = new Vec3[DOWN + 1][ACROSS + 1];
        for (int y = 0; y <= DOWN; y++) for (int x = 0; x <= ACROSS; x++) grid[y][x] = point(angle, top, height, 2F * x / ACROSS - 1, (float) y / DOWN, 0);
        Vec3 out = new Vec3(Mth.cos(angle), 0, Mth.sin(angle)), side = new Vec3(-out.z, 0, out.x);
        float u0 = picture % 2 * 0.5F, v0 = picture / 2 * 0.5F;
        List<Corner> face = new ArrayList<>(), rim = new ArrayList<>();
        for (int y = 0; y < DOWN; y++) {
            for (int x = 0; x < ACROSS; x++) {
                Vec3 a = grid[y][x], b = grid[y][x + 1], c = grid[y + 1][x + 1], d = grid[y + 1][x];
                Vec3 normal = normal(a, c, b, d, out);
                // Darker where the scutes above hang over it
                int shade = y == 0 ? 0xFF8C8C8C : y == 1 ? 0xFFC8C8C8 : -1;
                face.add(corner(a, x, y, u0, v0, normal, shade));
                face.add(corner(b, x + 1, y, u0, v0, normal, shade));
                face.add(corner(c, x + 1, y + 1, u0, v0, normal, shade));
                face.add(corner(d, x, y + 1, u0, v0, normal, shade));
            }
        }
        // Down one side, along the tip and up the other one
        List<int[]> edge = new ArrayList<>();
        for (int y = 0; y <= DOWN; y++) edge.add(new int[]{0, y});
        for (int x = 1; x <= ACROSS; x++) edge.add(new int[]{x, DOWN});
        for (int y = DOWN - 1; y >= 0; y--) edge.add(new int[]{ACROSS, y});
        Vec3 middle = grid[DOWN / 2][ACROSS / 2];
        for (int i = 0; i + 1 < edge.size(); i++) {
            int[] from = edge.get(i), to = edge.get(i + 1);
            Vec3 a = grid[from[1]][from[0]], b = grid[to[1]][to[0]];
            Vec3 c = point(angle, top, height, 2F * to[0] / ACROSS - 1, (float) to[1] / DOWN, -THICK);
            Vec3 d = point(angle, top, height, 2F * from[0] / ACROSS - 1, (float) from[1] / DOWN, -THICK);
            Vec3 normal = a.add(b).scale(0.5).subtract(middle).normalize();
            for (Object[] v : new Object[][]{{a, from}, {b, to}, {c, to}, {d, from}}) {
                int[] at = (int[]) v[1];
                rim.add(corner((Vec3) v[0], at[0], at[1], u0, v0, normal, 0xFF909090));
            }
        }
        return new Scute(row, point(angle, top, height, 0, 0, 0), middle, out, side, face, rim);
    }

    /** {@code across} from -1 to 1, {@code down} from 0 to 1. Broad above, round below, with a ridge in the middle and a raised lower edge. */
    private static Vec3 point(float angle, float top, float height, float across, float down, float deeper) {
        float narrow = down < 0.5F ? 1 : Mth.sqrt(Math.max(0.06F, 1 - Mth.square((down - 0.5F) / 0.53F)));
        float turn = angle + across * narrow * Mth.PI / AROUND * 1.42F;
        float h = top - height * down * (1 - 0.06F * across * across);
        float r = radius(h) + 0.015F + 0.085F * down + 0.035F * (1 - Math.abs(across)) + deeper;
        return new Vec3(Mth.cos(turn) * r, h, Mth.sin(turn) * r);
    }

    private static Vec3 normal(Vec3 a, Vec3 c, Vec3 b, Vec3 d, Vec3 out) {
        Vec3 normal = c.subtract(a).cross(d.subtract(b));
        if (normal.lengthSqr() < 1.0E-9) return out;
        normal = normal.normalize();
        return normal.dot(out) + normal.y * 0.3 < 0 ? normal.reverse() : normal;
    }

    private static Corner corner(Vec3 at, int x, int y, float u0, float v0, Vec3 normal, int shade) {
        // Half a pixel away from the neighbouring picture
        return new Corner(at, u0 + (0.5F + 31F * x / ACROSS) / 64, v0 + (0.5F + 31F * y / DOWN) / 64, normal, shade);
    }

    static void render(RenderLevelStageEvent event, ClientLevel level) {
        if (SkillEffects.SHELLS.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType solid = RenderType.entityCutoutNoCull(TEXTURE), glow = RenderType.entityTranslucentEmissive(GLOW);
        for (Map.Entry<Integer, SkillEffects.Shell> entry : SkillEffects.SHELLS.entrySet()) {
            if (!(level.getEntity(entry.getKey()) instanceof Player player)) continue;
            SkillEffects.Shell shell = entry.getValue();
            float flying = shell.flying(partialTick);
            // From the inside the edges of the screen show it. Flying scutes may be seen by everyone
            if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson() && flying < 1.5F) continue;
            Vec3 feet = player.getPosition(partialTick);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(feet.add(0, 1, 0)));
            float time = shell.age + partialTick, jolt = shell.jolt;
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(feet.x - camera.x + Mth.sin(time * 2.9F) * 0.05F * jolt, feet.y - camera.y, feet.z - camera.z + Mth.cos(time * 3.7F) * 0.05F * jolt);
            draw(shell, partialTick, pose, buffers.getBuffer(solid), light, 0, false);
            // Beats like a heart, and flares up with every hit
            float lit = flying >= 0 ? 1 : Mth.clamp(shell.shownFill * (0.7F + 0.3F * MutationLayer.heartbeat(time * 1.6F)) + 0.45F * jolt + 0.1F, 0, 1);
            draw(shell, partialTick, pose, buffers.getBuffer(glow), LightTexture.FULL_BRIGHT, Math.round(255 * lit), true);
            pose.popPose();
        }
        buffers.endBatch(solid);
        buffers.endBatch(glow);
    }

    private static void draw(SkillEffects.Shell shell, float partialTick, PoseStack pose, VertexConsumer buffer, int light, int alpha, boolean glow) {
        float flying = shell.flying(partialTick), closed = shell.closed(partialTick);
        for (int i = 0; i < SCUTES.size(); i++) {
            Scute scute = SCUTES.get(i);
            // From the ground up, row by row
            float here = Mth.clamp(closed * (1 + 0.1F * ROWS) - 0.1F * scute.row, 0, 1);
            if (here <= 0) continue;
            pose.pushPose();
            if (flying >= 0) {
                float gone = Mth.clamp(flying / SkillEffects.Shell.FLY, 0, 1), chance = Mth.frac(i * 0.618F);
                if (gone >= 1) {
                    pose.popPose();
                    continue;
                }
                // Fast at first, slowed by the air and pulled down
                float way = (4.2F + 2.6F * chance) * (1 - (1 - gone) * (1 - gone));
                Vec3 at = scute.middle.add(scute.out.scale(way)).add(0, (scute.middle.y - 0.7) * way * 0.35 + 1.1 * gone - 2.4 * gone * gone, 0);
                float size = gone < 0.6F ? 1 : (1 - gone) / 0.4F;
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(new Quaternionf().rotationAxis(flying * (0.5F + chance), (float) scute.side.x, chance - 0.5F, (float) scute.side.z));
                pose.scale(size, size, size);
                pose.translate(-scute.middle.x, -scute.middle.y, -scute.middle.z);
            } else if (here < 1) {
                // Folds down from its upper edge while it grows
                float open = 1 - Mth.sin(here * Mth.HALF_PI);
                pose.translate(scute.hinge.x, scute.hinge.y, scute.hinge.z);
                pose.mulPose(new Quaternionf().rotationAxis(open * 1.7F, (float) scute.side.x, 0, (float) scute.side.z));
                float size = 0.25F + 0.75F * here;
                pose.scale(size, size, size);
                pose.translate(-scute.hinge.x, -scute.hinge.y, -scute.hinge.z);
            }
            for (Corner corner : scute.face) put(pose, buffer, corner, light, glow ? FastColor.ARGB32.color(alpha, 0xFFFFFF) : corner.shade);
            if (!glow) for (Corner corner : scute.rim) put(pose, buffer, corner, light, corner.shade);
            pose.popPose();
        }
    }

    private static void put(PoseStack pose, VertexConsumer buffer, Corner corner, int light, int colour) {
        SkillRenderer.vertex(pose, buffer, corner.at, corner.u, corner.v, corner.normal, light, colour);
    }

    @SubscribeEvent
    public static void registerLayer(RegisterGuiLayersEvent event) {
        // Below everything, so that health and hotbar can still be read
        event.registerBelowAll(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "cocoon"), CocoonRenderer::renderView);
    }

    /** From the inside the scutes frame the view and leave its middle free. */
    private static void renderView(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()) return;
        SkillEffects.Shell shell = SkillEffects.SHELLS.get(minecraft.player.getId());
        if (shell == null) return;
        float partialTick = delta.getGameTimeDeltaPartialTick(false), time = shell.age + partialTick;
        float flying = shell.flying(partialTick);
        float closed = flying >= 0 ? 1 - Mth.clamp(flying / 5, 0, 1) : Mth.sin(shell.closed(partialTick) * Mth.HALF_PI);
        if (closed <= 0) return;
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        // Comes in from beyond the edges. Never smaller than the screen, not even when it shakes
        float size = 1.03F + (1 - closed) * 0.7F;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        float shake = shell.jolt * 0.012F * minecraft.options.screenEffectScale().get().floatValue();
        pose.translate(width * (0.5F + Mth.sin(time * 2.9F) * shake), height * (0.5F + Mth.cos(time * 3.7F) * shake), 0);
        pose.scale(size, size, 1);
        pose.translate(-width / 2F, -height / 2F, 0);
        RenderSystem.enableBlend();
        graphics.blit(VIEW, 0, 0, width, height, 0, 0, VIEW_WIDTH, VIEW_HEIGHT, VIEW_WIDTH, VIEW_HEIGHT);
        float lit = Mth.clamp(shell.shownFill * (0.7F + 0.3F * MutationLayer.heartbeat(time * 1.6F)) + 0.45F * shell.jolt + 0.08F, 0, 1);
        graphics.setColor(1, 1, 1, lit);
        graphics.blit(VIEW_GLOW, 0, 0, width, height, 0, 0, VIEW_WIDTH, VIEW_HEIGHT, VIEW_WIDTH, VIEW_HEIGHT);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        pose.popPose();
    }
}
