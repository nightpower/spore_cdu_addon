package com.Harbinger.sporeaddon.client.mutation;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The chitin as a solid shell: every pixel of its texture stands out of the skin as far as a height map says, with walls where
 * the next pixel is lower. Built once per resource reload. The same layout as {@link MutationModels#hull}.
 */
final class ScuteMesh {
    private static final int PIXELS = 2, SIZE = 64;
    private static final float GROW = 0.27F, GROW_HEAD = 0.54F;
    /** Position, the way it moves outwards, texture. */
    private static final int VERTEX = 8;
    /** Four vertices, the normal and the brightness. */
    private static final int QUAD = 4 * VERTEX + 4;

    static final class Part {
        private final float[] quads, glow;

        Part(float[] quads, float[] glow) {
            this.quads = quads;
            this.glow = glow;
        }

        /** {@code swell} multiplies the height of the scutes. */
        void render(PoseStack pose, VertexConsumer buffer, float swell, int light, int overlay) {
            draw(quads, pose.last(), buffer, swell, light, overlay, 0xFFFFFFFF);
        }

        void renderGlow(PoseStack pose, VertexConsumer buffer, float swell, int light, int overlay, int colour) {
            draw(glow, pose.last(), buffer, swell, light, overlay, colour);
        }
    }

    private final Map<String, Part> parts = new HashMap<>();

    private ScuteMesh() {}

    /** Null if the part could not be built, the flat skin takes its place then. */
    @Nullable
    Part part(String name) { return parts.get(name); }

    static ScuteMesh load(ResourceLocation heights, ResourceLocation glow) {
        ScuteMesh mesh = new ScuteMesh();
        try (InputStream heightFile = Minecraft.getInstance().getResourceManager().open(heights);
             InputStream glowFile = Minecraft.getInstance().getResourceManager().open(glow);
             NativeImage height = NativeImage.read(heightFile); NativeImage lit = NativeImage.read(glowFile)) {
            if (height.getWidth() != SIZE * PIXELS || height.getHeight() != SIZE * PIXELS
                    || lit.getWidth() != SIZE * PIXELS || lit.getHeight() != SIZE * PIXELS) throw new IOException("wrong size");
            mesh.parts.put("head", new Builder(height, lit, 0, 0, 8, 8, 8, -4, -8, -4, GROW_HEAD).build());
            mesh.parts.put("body", new Builder(height, lit, 16, 16, 8, 12, 4, -4, 0, -2, GROW).build());
            mesh.parts.put("arm", new Builder(height, lit, 40, 16, 4, 12, 4, -3, -2, -2, GROW).build());
            mesh.parts.put("slim_arm", new Builder(height, lit, 40, 32, 3, 12, 4, -2, -2, -2, GROW).build());
            mesh.parts.put("leg", new Builder(height, lit, 0, 16, 4, 12, 4, -2, 0, -2, GROW).build());
        } catch (IOException e) {
            LogUtils.getLogger().warn("No raised chitin, {} cannot be used: {}", heights, e.toString());
        }
        return mesh;
    }

    private static void draw(float[] quads, PoseStack.Pose pose, VertexConsumer buffer, float swell, int light, int overlay, int colour) {
        Matrix4f matrix = pose.pose();
        Vector3f at = new Vector3f(), normal = new Vector3f();
        for (int q = 0; q < quads.length; q += QUAD) {
            int n = q + 4 * VERTEX;
            pose.transformNormal(quads[n], quads[n + 1], quads[n + 2], normal);
            float shade = quads[n + 3];
            int tint = shade == 1 ? colour : FastColor.ARGB32.color(FastColor.ARGB32.alpha(colour), Math.round(FastColor.ARGB32.red(colour) * shade),
                    Math.round(FastColor.ARGB32.green(colour) * shade), Math.round(FastColor.ARGB32.blue(colour) * shade));
            for (int v = q; v < n; v += VERTEX) {
                matrix.transformPosition(quads[v] + quads[v + 3] * swell, quads[v + 1] + quads[v + 4] * swell, quads[v + 2] + quads[v + 5] * swell, at);
                buffer.addVertex(at.x, at.y, at.z, tint, quads[v + 6], quads[v + 7], overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }

    /** One box of the body. */
    private static final class Builder {
        /** A wall gets darker towards the skin, which reads as the shadow below the edge of a scute. */
        private static final float WALL = 0.72F, WALL_BELOW = 0.5F;
        /** At the edges of the box scutes of two sides meet. A little less than their height, or their faces would flicker in one plane. */
        private static final float CORNER = 0.97F;

        private final NativeImage heights, lit;
        private final int u, v, w, h, d;
        private final float grow;
        private final Vector3f min;
        private final FloatArrayList quads = new FloatArrayList(), glow = new FloatArrayList();

        // The side that is being built: its first corner, its two directions along the texture and the way out
        private Vector3f corner, across, down, out;
        private int startX, startY, columns, rows;
        private float stepAcross, stepDown;

        Builder(NativeImage heights, NativeImage lit, int u, int v, int w, int h, int d, float x, float y, float z, float grow) {
            this.heights = heights;
            this.lit = lit;
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
            this.d = d;
            this.grow = grow;
            min = new Vector3f(x - grow, y - grow, z - grow);
        }

        Part build() {
            float x = min.x, y = min.y, z = min.z, toX = x + w + 2 * grow, toY = y + h + 2 * grow, toZ = z + d + 2 * grow;
            side(u + d, v, w, d, new Vector3f(x, y, toZ), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), new Vector3f(0, -1, 0));
            side(u + d + w, v, w, d, new Vector3f(x, toY, toZ), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0));
            side(u, v + d, d, h, new Vector3f(x, y, toZ), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0), new Vector3f(-1, 0, 0));
            side(u + d, v + d, w, h, new Vector3f(x, y, z), new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, -1));
            side(u + d + w, v + d, d, h, new Vector3f(toX, y, z), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0), new Vector3f(1, 0, 0));
            side(u + 2 * d + w, v + d, w, h, new Vector3f(toX, y, toZ), new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1));
            return new Part(quads.toFloatArray(), glow.toFloatArray());
        }

        private void side(int atU, int atV, int width, int height, Vector3f corner, Vector3f across, Vector3f down, Vector3f out) {
            this.corner = corner;
            this.across = across;
            this.down = down;
            this.out = out;
            startX = atU * PIXELS;
            startY = atV * PIXELS;
            columns = width * PIXELS;
            rows = height * PIXELS;
            stepAcross = (width + 2 * grow) / columns;
            stepDown = (height + 2 * grow) / rows;
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < columns; column++) {
                    float high = height(column, row);
                    if (high <= 0) continue;
                    // Neighbours of the same height share one face
                    int end = column + 1;
                    while (end < columns && height(end, row) == high) end++;
                    top(quads, column, end, row, high);
                    for (int i = column; i < end; i++) {
                        if (isLit(i, row)) top(glow, i, i + 1, row, high);
                    }
                    walls(column, end, row, high, -1);
                    walls(column, end, row, high, 1);
                    wall(column, column + 1, row, high, height(column - 1, row), -1, 0);
                    wall(end - 1, end, row, high, height(end, row), 1, 0);
                    column = end - 1;
                }
            }
        }

        /** 0 where there is no chitin, and beyond the edge of this side. */
        private float height(int column, int row) {
            if (column < 0 || row < 0 || column >= columns || row >= rows) return 0;
            int pixel = heights.getPixelRGBA(startX + column, startY + row);
            return FastColor.ABGR32.alpha(pixel) == 0 ? 0 : Math.max(1, FastColor.ABGR32.red(pixel)) / 100F;
        }

        private boolean isLit(int column, int row) { return FastColor.ABGR32.alpha(lit.getPixelRGBA(startX + column, startY + row)) > 0; }

        private void top(FloatArrayList into, int from, int to, int row, float high) {
            vertex(into, from, row, high, from, row);
            vertex(into, to, row, high, to, row);
            vertex(into, to, row + 1, high, to, row + 1);
            vertex(into, from, row + 1, high, from, row + 1);
            finish(into, out, 1);
        }

        /** Above or below a run of pixels. Where the neighbours are of one height too, one face is enough. */
        private void walls(int from, int to, int row, float high, int downwards) {
            for (int i = from; i < to; ) {
                float low = height(i, row + downwards);
                int end = i + 1;
                while (end < to && height(end, row + downwards) == low) end++;
                wall(i, end, row, high, low, 0, downwards);
                i = end;
            }
        }

        /** From the height of this pixel down to that of its neighbour, in the colours of these pixels. */
        private void wall(int column, int end, int row, float high, float low, int sideways, int downwards) {
            if (low >= high) return;
            int fromX = sideways > 0 ? end : column, toX = sideways < 0 ? column : end;
            int fromY = downwards > 0 ? row + 1 : row, toY = downwards < 0 ? row : row + 1;
            float textureY = row + 0.5F;
            float textureFrom = sideways == 0 ? column : column + 0.5F, textureTo = sideways == 0 ? end : textureFrom;
            vertex(quads, fromX, fromY, high, textureFrom, textureY);
            vertex(quads, toX, toY, high, textureTo, textureY);
            vertex(quads, toX, toY, low, textureTo, textureY);
            vertex(quads, fromX, fromY, low, textureFrom, textureY);
            Vector3f normal = new Vector3f(across).mul(sideways).add(new Vector3f(down).mul(downwards));
            finish(quads, normal, downwards > 0 ? WALL_BELOW : WALL);
        }

        private void vertex(FloatArrayList into, int column, int row, float high, float textureX, float textureY) {
            Vector3f at = new Vector3f(corner).add(new Vector3f(across).mul(column * stepAcross)).add(new Vector3f(down).mul(row * stepDown));
            Vector3f way = new Vector3f(out).mul(high);
            if (column == 0 || column == columns) way.add(new Vector3f(across).mul(column == 0 ? -high * CORNER : high * CORNER));
            if (row == 0 || row == rows) way.add(new Vector3f(down).mul(row == 0 ? -high * CORNER : high * CORNER));
            into.add(at.x / 16);
            into.add(at.y / 16);
            into.add(at.z / 16);
            into.add(way.x / 16);
            into.add(way.y / 16);
            into.add(way.z / 16);
            into.add((startX + textureX) / (SIZE * PIXELS));
            into.add((startY + textureY) / (SIZE * PIXELS));
        }

        private static void finish(FloatArrayList into, Vector3f normal, float shade) {
            into.add(normal.x);
            into.add(normal.y);
            into.add(normal.z);
            into.add(shade);
        }
    }
}
