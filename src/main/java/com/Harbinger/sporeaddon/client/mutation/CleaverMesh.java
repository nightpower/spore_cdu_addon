package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;

/**
 * The cleaver of Fungal Infection: Spore as a solid blade. It is built from the picture of the item itself, so it has the same
 * shape, colours and frames, and follows a resource pack that changes them. Every pixel gets a depth: the middle of the
 * blade is thick, its edges, teeth and fingers are thin, and the flesh lies lower than the bones on it.
 */
final class CleaverMesh {
    private static final ResourceLocation PICTURE = ResourceLocation.parse("spore:textures/item/cleaver.png");
    /** Every pixel brings its own colour. */
    static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** As in the .mcmeta of the picture. */
    private static final int FRAME_TICKS = 12;
    /** Size of a pixel in model units, for a picture 32 pixels wide. */
    private static final float PIXEL = 1;
    /** The pixel that sits in the wrist, in parts of the width: just below the guard, so that the fist is inside the arm. */
    private static final float WRIST_X = 11.5F / 32, WRIST_Y = 19F / 32;
    /** The palm and the handle begin that far behind the guard, and below the hook that grows back over the arm. An arm needs neither. */
    private static final float HANDLE_ALONG = -12.5F / 32, HANDLE_ACROSS = 27F / 32;
    private static final float THIN = 0.5F, THICKER = 0.26F, THICKEST = 1.3F, FLESH = 0.25F;
    /** Position, normal, colour. */
    private static final int VERTEX = 7;

    private final float[][] frames;

    private CleaverMesh(float[][] frames) { this.frames = frames; }

    /** Without frames if the picture cannot be read. */
    static CleaverMesh load() {
        try (InputStream file = Minecraft.getInstance().getResourceManager().open(PICTURE); NativeImage image = NativeImage.read(file)) {
            int size = image.getWidth();
            float[][] frames = new float[Math.max(1, image.getHeight() / size)][];
            for (int i = 0; i < frames.length; i++) frames[i] = new Builder(image, size, i * size).build();
            return new CleaverMesh(frames);
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("No blade for the cleaver arm, {} cannot be used: {}", PICTURE, e.toString());
            return new CleaverMesh(new float[0][]);
        }
    }

    /** Around the wrist, with the blade along y and its teeth towards z. */
    void render(PoseStack pose, VertexConsumer buffer, long time, int light, int overlay) {
        if (frames.length == 0) return;
        float[] vertices = frames[(int) Math.floorMod(time / FRAME_TICKS, (long) frames.length)];
        PoseStack.Pose last = pose.last();
        Matrix4f matrix = last.pose();
        Vector3f at = new Vector3f(), normal = new Vector3f();
        for (int i = 0; i < vertices.length; i += VERTEX) {
            matrix.transformPosition(vertices[i], vertices[i + 1], vertices[i + 2], at);
            last.transformNormal(vertices[i + 3], vertices[i + 4], vertices[i + 5], normal);
            buffer.addVertex(at.x, at.y, at.z, Float.floatToRawIntBits(vertices[i + 6]), 0.5F, 0.5F, overlay, light, normal.x, normal.y, normal.z);
        }
    }

    private static final class Builder {
        private final NativeImage image;
        private final int size, top;
        private final float unit;
        private final float[][] half;
        private final FloatArrayList vertices = new FloatArrayList();

        Builder(NativeImage image, int size, int top) {
            this.image = image;
            this.size = size;
            this.top = top;
            unit = PIXEL * 32 / size;
            half = new float[size][size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) half[y][x] = depth(x, y);
        }

        private boolean isSolid(int x, int y) {
            return x >= 0 && y >= 0 && x < size && y < size && !(x - y < HANDLE_ALONG * size && x + y >= HANDLE_ACROSS * size)
                    && FastColor.ABGR32.alpha(image.getPixelRGBA(x, top + y)) > 25;
        }

        /** Half of the thickness in model units. */
        private float depth(int x, int y) {
            if (!isSolid(x, y)) return 0;
            int reach = size / 4;
            float edge = reach;
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    if (!isSolid(x + dx, y + dy)) edge = Math.min(edge, Mth.sqrt(dx * dx + dy * dy));
                }
            }
            float depth = Math.min(THICKEST, THIN + (edge - 1) * unit * THICKER);
            // Bone is bright in every channel, flesh only in red
            return FastColor.ABGR32.green(image.getPixelRGBA(x, top + y)) < 70 ? Math.max(THIN * 0.7F, depth - FLESH) : depth;
        }

        private float half(int x, int y) { return x < 0 || y < 0 || x >= size || y >= size ? 0 : half[y][x]; }

        float[] build() {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    float thick = half[y][x];
                    if (thick <= 0) continue;
                    float colour = colour(x, y);
                    for (int side = -1; side <= 1; side += 2) {
                        float out = side * thick;
                        vertex(x, y, out, side, 0, 0, colour);
                        vertex(x + 1, y, out, side, 0, 0, colour);
                        vertex(x + 1, y + 1, out, side, 0, 0, colour);
                        vertex(x, y + 1, out, side, 0, 0, colour);
                    }
                    wall(x, y, x, y, x, y + 1, -1, 0);
                    wall(x, y, x + 1, y, x + 1, y + 1, 1, 0);
                    wall(x, y, x, y, x + 1, y, 0, -1);
                    wall(x, y, x, y + 1, x + 1, y + 1, 0, 1);
                }
            }
            return vertices.toFloatArray();
        }

        /** Between this pixel and a thinner neighbour, on both sides of the blade. */
        private void wall(int x, int y, int fromX, int fromY, int toX, int toY, int dx, int dy) {
            float high = half[y][x], low = half(x + dx, y + dy);
            if (low >= high) return;
            if (low <= 0) {
                strip(x, y, fromX, fromY, toX, toY, dx, dy, -high, high);
            } else {
                strip(x, y, fromX, fromY, toX, toY, dx, dy, low, high);
                strip(x, y, fromX, fromY, toX, toY, dx, dy, -high, -low);
            }
        }

        private void strip(int x, int y, int fromX, int fromY, int toX, int toY, int dx, int dy, float from, float to) {
            // The direction in the picture, turned like the picture
            float colour = colour(x, y);
            float ny = (dx - dy) * Mth.SQRT_OF_TWO / 2, nz = (dx + dy) * Mth.SQRT_OF_TWO / 2;
            vertex(fromX, fromY, from, 0, ny, nz, colour);
            vertex(toX, toY, from, 0, ny, nz, colour);
            vertex(toX, toY, to, 0, ny, nz, colour);
            vertex(fromX, fromY, to, 0, ny, nz, colour);
        }

        /** As the bits of an opaque ARGB colour. Kept in a float only to be stored with the rest, never calculated with. */
        private float colour(int x, int y) {
            int pixel = image.getPixelRGBA(x, top + y);
            // Alpha 254: with 255 and some colours the bits would be no number, which not every copy keeps
            return Float.intBitsToFloat(FastColor.ARGB32.color(254, FastColor.ABGR32.red(pixel), FastColor.ABGR32.green(pixel), FastColor.ABGR32.blue(pixel)));
        }

        /** The blade lies across the picture, from the lower left to the upper right corner, with the teeth on the lower right. */
        private void vertex(float x, float y, float out, float nx, float ny, float nz, float colour) {
            float px = (x - WRIST_X * size) * unit, py = (y - WRIST_Y * size) * unit;
            vertices.add(out / 16);
            vertices.add((px - py) * Mth.SQRT_OF_TWO / 2 / 16);
            vertices.add((px + py) * Mth.SQRT_OF_TWO / 2 / 16);
            vertices.add(nx);
            vertices.add(ny);
            vertices.add(nz);
            vertices.add(colour);
        }
    }
}
