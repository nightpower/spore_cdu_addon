package com.Harbinger.sporeaddon.unknown.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import java.util.Random;

/** Puts bodies together from random pieces. The same seed always gives the same body. */
final class FleshShapes {
    /** The texture has two columns of patches, each patch is one kind of flesh. */
    private static final int TEXTURE = 128, PATCH_WIDTH = 64, PATCH_HEIGHT = 32;
    private static final int BONE = 6, DETAIL = 7;
    private static final float GROUND = 24;
    /** Seeds whose bodies look right. */
    private static final long[] SEEDS = {3, 11, 24, 37, 52, 68};

    private final Random random;

    private FleshShapes(long seed) { random = new Random(seed); }

    static LayerDefinition creature(int shape) {
        MeshDefinition mesh = new MeshDefinition();
        new FleshShapes(SEEDS[shape]).creature(mesh.getRoot());
        return LayerDefinition.create(mesh, TEXTURE, TEXTURE);
    }

    static LayerDefinition chunk() {
        MeshDefinition mesh = new MeshDefinition();
        new FleshShapes(5).chunk(mesh.getRoot());
        return LayerDefinition.create(mesh, TEXTURE, TEXTURE);
    }

    static LayerDefinition worm() {
        MeshDefinition mesh = new MeshDefinition();
        new FleshShapes(21).worm(mesh.getRoot());
        return LayerDefinition.create(mesh, TEXTURE, TEXTURE);
    }

    /** Twice as detailed as the ordinary worm. */
    static LayerDefinition boss() {
        MeshDefinition mesh = new MeshDefinition();
        new FleshShapes(33).boss(mesh.getRoot());
        return LayerDefinition.create(mesh, TEXTURE, TEXTURE);
    }

    /** One link of the tentacle, 4 long, and its clawed tip. Both start at the origin and point to +z. */
    static LayerDefinition tentacle() {
        MeshDefinition mesh = new MeshDefinition();
        FleshShapes shapes = new FleshShapes(2);
        mesh.getRoot().addOrReplaceChild("link", shapes.cube(CubeListBuilder.create(), 0, -1.5F, -1.5F, 0, 3, 3, 4), PartPose.ZERO);
        PartDefinition tip = mesh.getRoot().addOrReplaceChild("tip", shapes.cube(CubeListBuilder.create(), 4, -2, -2, -1, 4, 4, 4), PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            tip.addOrReplaceChild("claw" + i, shapes.cube(CubeListBuilder.create(), BONE, -0.5F, 1, 1, 1, 1, 6),
                    PartPose.rotation(0, 0, Mth.TWO_PI * i / 3));
        }
        return LayerDefinition.create(mesh, TEXTURE, TEXTURE);
    }

    private float between(double min, double max) { return (float) (min + random.nextDouble() * (max - min)); }

    private int whole(int min, int max) { return min + random.nextInt(max - min + 1); }

    /** Any flesh, but no bone. */
    private int kind() { return random.nextInt(BONE); }

    private CubeListBuilder cube(CubeListBuilder builder, int kind, float x, float y, float z, int w, int h, int d) {
        int u = kind % 2 * PATCH_WIDTH + random.nextInt(Math.max(1, PATCH_WIDTH - 2 * (w + d) + 1));
        int v = kind / 2 * PATCH_HEIGHT + random.nextInt(Math.max(1, PATCH_HEIGHT - (d + h) + 1));
        return builder.texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    /** A piece centred on its own pivot, so that it can swell. */
    private CubeListBuilder lump(int kind, int w, int h, int d) {
        return cube(CubeListBuilder.create(), kind, -w / 2F, -h / 2F, -d / 2F, w, h, d);
    }

    private void creature(PartDefinition root) {
        int legs = whole(3, 5);
        float hip = GROUND - 9;
        for (int i = 0; i < legs; i++) {
            double angle = Mth.TWO_PI * (i + between(-0.2, 0.2)) / legs + 0.6;
            int length = 9 + whole(0, 3), width = whole(3, 5), kind = kind();
            CubeListBuilder leg = cube(CubeListBuilder.create(), kind, -width / 2F, 9 - length, -width / 2F, width, length, width);
            // A foot of another animal
            cube(leg, random.nextBoolean() ? BONE : kind(), -width / 2F - 0.5F, 7.05F, -width / 2F - 1.5F, width + 1, 2, width + 2);
            root.addOrReplaceChild("leg" + i, leg, PartPose.offset((float) Math.cos(angle) * between(4, 5.5), hip, (float) Math.sin(angle) * between(3.5, 5)));
        }

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, hip, 0));
        body.addOrReplaceChild("lump0", lump(kind(), 11, 9, 10), PartPose.offsetAndRotation(0, -3, 0, between(-0.15, 0.15), between(-0.3, 0.3), between(-0.2, 0.2)));
        int lumps = whole(5, 7);
        for (int i = 1; i < lumps; i++) {
            double angle = Mth.TWO_PI * i / (lumps - 1) + between(-0.4, 0.4);
            body.addOrReplaceChild("lump" + i, lump(kind(), whole(5, 9), whole(5, 8), whole(5, 8)),
                    PartPose.offsetAndRotation((float) Math.cos(angle) * between(3, 5.5), between(-13, -4), (float) Math.sin(angle) * between(2, 4.5),
                            between(-0.5, 0.5), between(-0.8, 0.8), between(-0.5, 0.5)));
        }
        // Broken bones stick out of the back
        for (int i = 0, bones = whole(2, 5); i < bones; i++) {
            int length = whole(5, 9);
            body.addOrReplaceChild("bone" + i, cube(CubeListBuilder.create(), BONE, -0.5F, -length, -0.5F, 1, length, 1),
                    PartPose.offsetAndRotation(between(-4, 4), between(-10, -5), between(1, 4), between(-1.3, -0.3), 0, between(-0.7, 0.7)));
        }
        head(body, "head0", between(-3, 3), between(-14, -11), -4, 1);
        if (random.nextInt(3) == 0) head(body, "head1", random.nextBoolean() ? 6 : -6, between(-9, -6), -3, 0);

        int arms = whole(2, 3);
        for (int i = 0; i < arms; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            int upper = whole(6, 9), lower = whole(5, 9), width = whole(3, 4);
            PartDefinition arm = body.addOrReplaceChild("arm" + i, cube(CubeListBuilder.create(), kind(), -width / 2F, -1.5F, -width / 2F, width, upper, width),
                    PartPose.offsetAndRotation(side * between(6, 7.5), i == 2 ? -3 : between(-11, -7), between(-2, 1), between(-0.9, -0.4), 0, -side * between(0.15, 0.5)));
            CubeListBuilder hand = cube(CubeListBuilder.create(), kind(), -1.5F, 0, -1.5F, 3, lower, 3);
            for (int claw = -1; claw <= 1; claw++) cube(hand, BONE, claw * 1.3F - 0.5F, lower - 0.5F, -1, 1, whole(2, 4), 1);
            arm.addOrReplaceChild("hand", hand, PartPose.offsetAndRotation(0, upper - 2, 0, between(-0.9, -0.3), 0, 0));
        }
    }

    private void head(PartDefinition body, String name, float x, float y, float z, int big) {
        int w = 6 + big, kind = kind();
        PartDefinition head = body.addOrReplaceChild(name, cube(CubeListBuilder.create(), kind, -w / 2F, -4 - big, -w + 1, w, 4 + big, w), PartPose.offset(x, y, z));
        CubeListBuilder jaw = cube(CubeListBuilder.create(), random.nextBoolean() ? kind : kind(), -w / 2F + 0.5F, 0, -w + 1, w - 1, 2, w - 1);
        CubeListBuilder teeth = CubeListBuilder.create();
        for (int i = 0; i < w - 2; i += 2) {
            cube(teeth, BONE, -w / 2F + 1 + i, -0.2F, -w + 1.1F, 1, 2, 1);
            cube(jaw, BONE, -w / 2F + 1.7F + i, -1.8F, -w + 1.2F, 1, 2, 1);
        }
        head.addOrReplaceChild("teeth", teeth, PartPose.ZERO);
        head.addOrReplaceChild("jaw", jaw, PartPose.rotation(0.35F, 0, between(-0.1, 0.1)));
        // Eyes of different animals, never where they should be
        CubeListBuilder eyes = CubeListBuilder.create();
        for (int i = 0, count = whole(2, 4); i < count; i++) {
            eyes.texOffs(PATCH_WIDTH + 8 * random.nextInt(4), DETAIL / 2 * PATCH_HEIGHT)
                    .addBox(-w / 2F + 0.3F + i * (w - 2.6F) / (count - 1), -3.5F - big + between(0, 2), -w + 0.6F, 2, 2, 1);
        }
        head.addOrReplaceChild("eyes", eyes, PartPose.ZERO);
    }

    /** Segments hang one on another from the head to the tail, so that turning one carries the rest along. */
    private void worm(PartDefinition root) {
        int[] sizes = {9, 10, 10, 9, 9, 9, 8, 8, 7, 6, 4, 3};
        int[] kinds = {1, 4, 1, 2, 4, 1, 4, 1, 2, 4, 1, 0};
        float length = 5.5F;
        PartDefinition parent = root;
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            CubeListBuilder segment = cube(CubeListBuilder.create(), kinds[i], -size / 2F, -size / 2F, 0, size, size - 1, 6);
            // The first one hangs in the air, the others lie on the ground
            float drop = i == 0 ? GROUND - 7 : i == 1 ? 1.5F : (sizes[i - 1] - size) / 2F;
            PartDefinition next = parent.addOrReplaceChild("segment" + i, segment, PartPose.offset(0, drop, i == 0 ? -7 : length));
            if (i > 0 && i < sizes.length - 1) {
                next.addOrReplaceChild("spike", cube(CubeListBuilder.create(), BONE, -0.5F, -whole(3, 5), -0.5F, 1, 5, 1),
                        PartPose.offsetAndRotation(between(-1, 1), -size / 2F + 0.5F, 3, between(-0.9F, -0.4F), 0, between(-0.3, 0.3)));
                next.addOrReplaceChild("sore", lump(0, size - 3, 3, 4), PartPose.offsetAndRotation(between(-2, 2), -size / 2F + 1, 3, 0, between(-0.4, 0.4), between(-0.3, 0.3)));
            }
            parent = next;
        }
        PartDefinition head = root.getChild("segment0");
        head.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(PATCH_WIDTH + 36, DETAIL / 2 * PATCH_HEIGHT + 4).addBox(-3.5F, -4, -0.6F, 7, 7, 1), PartPose.ZERO);
        // Four jaws like petals around the maw
        for (int i = 0; i < 4; i++) {
            PartDefinition side = head.addOrReplaceChild("side" + i, CubeListBuilder.create(), PartPose.offsetAndRotation(0, -0.5F, 0.5F, 0, 0, Mth.HALF_PI * i));
            CubeListBuilder jaw = cube(CubeListBuilder.create(), i % 2 == 0 ? 1 : 4, -3.5F, -1, -7, 7, 2, 7);
            for (int tooth = 0; tooth < 3; tooth++) cube(jaw, BONE, -2.8F + tooth * 2.3F, 0.7F, -6.8F + tooth % 2, 1, 2, 1);
            for (int tooth = 0; tooth < 2; tooth++) cube(jaw, BONE, -1.7F + tooth * 2.3F, 0.7F, -3.5F, 1, 2, 1);
            side.addOrReplaceChild("jaw", jaw, PartPose.offset(0, -4, 0));
        }
    }

    private void boss(PartDefinition root) {
        int[] sizes = {18, 20, 20, 20, 19, 19, 18, 17, 16, 15, 13, 11, 9, 7, 5};
        int[] kinds = {3, 0, 3, 4, 3, 0, 3, 4, 3, 0, 3, 4, 3, 0, 3};
        PartDefinition parent = root;
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            CubeListBuilder segment = cube(CubeListBuilder.create(), kinds[i], -size / 2F, -size / 2F, 0, size, size - 1, 12);
            float drop = i == 0 ? GROUND - 14 : i == 1 ? 4 : (sizes[i - 1] - size) / 2F;
            PartDefinition next = parent.addOrReplaceChild("segment" + i, segment, PartPose.offset(0, drop, i == 0 ? -14 : 11));
            float top = -size / 2F;
            if (i > 0 && i < sizes.length - 1) {
                // A crest of bones, plates of dead hide and open flesh between them
                for (int j = 0; j < 3; j++) {
                    int length = Math.max(4, size / 2 + (j == 1 ? 3 : -2));
                    next.addOrReplaceChild("spike" + j, cube(CubeListBuilder.create(), BONE, -1, -length, -1, 2, length, 2),
                            PartPose.offsetAndRotation((j - 1) * size * 0.32F, top + 1, 6 + between(-2, 2), between(-0.9, -0.5), 0, (j - 1) * 0.5F));
                }
                next.addOrReplaceChild("plate", lump(i % 2 == 0 ? 0 : 3, size - 4, 4, 9), PartPose.offsetAndRotation(0, top, 6, between(-0.15, 0.05), between(-0.1, 0.1), 0));
                for (int side = -1; side <= 1; side += 2) {
                    next.addOrReplaceChild(side < 0 ? "soreLeft" : "soreRight", lump(whole(0, 1) * 4, 4, whole(5, 8), whole(5, 8)),
                            PartPose.offsetAndRotation(side * size / 2F, between(-3, 2), 6, between(-0.4, 0.4), 0, between(-0.3, 0.3)));
                    PartDefinition claw = next.addOrReplaceChild(side < 0 ? "clawLeft" : "clawRight", cube(CubeListBuilder.create(), 3, -1.5F, 0, -1.5F, 3, 7, 3),
                            PartPose.offsetAndRotation(side * (size / 2F - 1), size / 2F - 6, 5, -0.3F, 0, -side * 1.0F));
                    claw.addOrReplaceChild("tip", cube(CubeListBuilder.create(), BONE, -1, 0, -1, 2, 7, 2), PartPose.offsetAndRotation(0, 6, 0, 0, 0, side * 0.8F));
                }
            }
            parent = next;
        }
        PartDefinition head = root.getChild("segment0");
        head.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(PATCH_WIDTH + 2, DETAIL / 2 * PATCH_HEIGHT + 4).addBox(-7, -8, -1, 14, 14, 1), PartPose.ZERO);
        // Four big jaws, and four narrow ones between them that stand further back
        for (int i = 0; i < 8; i++) {
            boolean big = i < 4;
            PartDefinition side = head.addOrReplaceChild("side" + i, CubeListBuilder.create(),
                    PartPose.offsetAndRotation(0, -1, big ? 1 : 3, 0, 0, Mth.HALF_PI * i + (big ? 0 : Mth.HALF_PI / 2)));
            int width = big ? 13 : 6, length = big ? 15 : 13;
            CubeListBuilder jaw = cube(CubeListBuilder.create(), big ? (i % 2 == 0 ? 3 : 0) : 4, -width / 2F, -2, -length, width, big ? 4 : 3, length);
            for (int row = 0; row < 3; row++) {
                for (int tooth = 0; tooth < (big ? 4 : 1); tooth++) {
                    cube(jaw, BONE, big ? -5.6F + tooth * 3.2F + row % 2 * 0.8F : -0.7F, 1, -length + 0.5F + row * 4, 1, row == 0 ? 5 : 3, 1);
                }
            }
            side.addOrReplaceChild("jaw", jaw, PartPose.offset(0, big ? -8 : -10, 0));
        }
        // Eyes of everything it has eaten, all over the front
        CubeListBuilder eyes = CubeListBuilder.create();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 5; i++) {
                eyes.texOffs(PATCH_WIDTH + 8 * random.nextInt(4), DETAIL / 2 * PATCH_HEIGHT);
                eyes.addBox(-1 + side * between(3, 7), -9.6F + between(-0.2, 0.2), 3 + i * 1.8F, 2, 2, 1);
            }
        }
        head.addOrReplaceChild("eyes", eyes, PartPose.ZERO);
    }

    private void chunk(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, GROUND, 0));
        body.addOrReplaceChild("lump0", lump(0, 11, 8, 10), PartPose.offsetAndRotation(0, -4, 0, 0, 0.3F, 0));
        for (int i = 1; i < 6; i++) {
            double angle = Mth.TWO_PI * i / 5;
            body.addOrReplaceChild("lump" + i, lump(i, whole(5, 7), whole(4, 6), whole(5, 7)),
                    PartPose.offsetAndRotation((float) Math.cos(angle) * 5, between(-7, -2), (float) Math.sin(angle) * 5, between(-0.4, 0.4), (float) angle, between(-0.4, 0.4)));
        }
        for (int i = 0; i < 6; i++) {
            double angle = Mth.TWO_PI * (i + between(-0.2, 0.2)) / 6;
            body.addOrReplaceChild("root" + i, cube(CubeListBuilder.create(), 4, -1, -1, 0, 2, 2, whole(8, 11)), PartPose.offsetAndRotation(0, -0.6F, 0, 0, (float) angle, 0));
        }
        body.addOrReplaceChild("bone0", cube(CubeListBuilder.create(), BONE, -0.5F, -8, -0.5F, 1, 8, 1), PartPose.offsetAndRotation(2, -6, 1, -0.4F, 0, 0.5F));
        body.addOrReplaceChild("bone1", cube(CubeListBuilder.create(), BONE, -0.5F, -6, -0.5F, 1, 6, 1), PartPose.offsetAndRotation(-3, -6, 0, 0.2F, 0, -0.6F));
        body.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(PATCH_WIDTH, DETAIL / 2 * PATCH_HEIGHT).addBox(-1, -6, -5.8F, 2, 2, 1), PartPose.rotation(0, 0.3F, 0));
    }
}
