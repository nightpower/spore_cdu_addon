package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Shapes of the grown body parts, in the space of the player part they sit on. Arm parts are for the right arm,
 * wings for the left side, the renderer mirrors them. Textures have two pixels per model unit.
 */
public final class MutationModels {
    /** Painted after the cleaver of Spore, one for every frame of the item. See art/cleaver.py. */
    private static final ResourceLocation[] CLEAVER_TEXTURES = {texture("cleaver_1"), texture("cleaver_2"), texture("cleaver_3"), texture("cleaver_4")};

    /** Changes as fast as the picture of the item. */
    static ResourceLocation cleaverTexture(long time) { return CLEAVER_TEXTURES[(int) Math.floorMod(time / 12, (long) CLEAVER_TEXTURES.length)]; }
    public static final ResourceLocation CLAWS_TEXTURE = texture("claws");
    public static final ResourceLocation GROWTHS_TEXTURE = texture("growths");
    public static final ResourceLocation WING_TEXTURE = texture("wing");
    public static final ResourceLocation TENTACLE_TEXTURE = texture("tentacle");
    public static final ResourceLocation VEINS_TEXTURE = texture("veins");

    public static final ResourceLocation MAW_TEXTURE = texture("maw");

    /** Patches of chitin with threads of mycelium around them, larger with every level. */
    static final ResourceLocation[] CHITIN_TEXTURES = {texture("chitin_skin_1"), texture("chitin_skin_2"), texture("chitin_skin_3")};
    /** How far every pixel of the chitin stands out: red is the height in hundredths of a model unit. */
    static final ResourceLocation[] CHITIN_HEIGHTS = {texture("chitin_height_1"), texture("chitin_height_2"), texture("chitin_height_3")};
    /** How thick the chitin of a level is compared to that of the second one, as in THICK of art/mutation_skins.py. */
    static float thickness(int level) { return level <= 1 ? 0.45F : level == 2 ? 1 : 1.6F; }

    /** The flesh between the scutes, lit up by the heartbeat. */
    static final ResourceLocation[] CHITIN_GLOW_TEXTURES = {texture("chitin_glow_1"), texture("chitin_glow_2"), texture("chitin_glow_3")};
    static final ResourceLocation HEART_TEXTURE = texture("heart"), HEART_GLOW_TEXTURE = texture("heart_glow");
    static final ResourceLocation FUNGI_TEXTURE = texture("fungi");
    public static final ResourceLocation BURST_TENTACLE_TEXTURE = texture("burst_tentacle");
    public static final ResourceLocation BURST_TENTACLE_GLOW_TEXTURE = texture("burst_tentacle_glow");
    /** The flesh of a hunger burst: frames 1 to 6 creep down a body part until it is covered, 7 to 11 leave it from the top. */
    static final ResourceLocation[] FLESH_TEXTURES = frames("burst_flesh_"), FLESH_GLOW_TEXTURES = frames("burst_glow_");

    private static final ModelLayerLocation CHITIN = layer("chitin_skin");
    private static final ModelLayerLocation HEART = layer("heart");
    private static final ModelLayerLocation FUNGI = layer("fungi");
    private static final ModelLayerLocation FLESH = layer("burst_flesh");
    private static final ModelLayerLocation CLEAVER = layer("cleaver");
    private static final ModelLayerLocation CLAWS = layer("claws");
    private static final ModelLayerLocation GROWTHS = layer("growths");
    private static final ModelLayerLocation WING = layer("wing");
    private static final ModelLayerLocation TENTACLE = layer("tentacle");

    private static final ModelLayerLocation MAW = layer("maw");

    /** Baked shapes, replaced on every resource reload. Null until the first one. */
    static MutationModels baked;

    /** The flat chitin for below worn armor, and the raised scutes by level and name of the part. */
    final ModelPart chitin;
    final ScuteMesh[] scutes = new ScuteMesh[CHITIN_HEIGHTS.length];
    final ModelPart heart;
    final ModelPart fungi;
    final ModelPart flesh;
    final ModelPart cleaver;
    final ModelPart claws;
    final ModelPart growths;
    final ModelPart wing;
    final ModelPart tentacle;
    final ModelPart maw;

    private MutationModels(EntityModelSet models) {
        chitin = models.bakeLayer(CHITIN);
        for (int i = 0; i < scutes.length; i++) scutes[i] = ScuteMesh.load(CHITIN_HEIGHTS[i], CHITIN_GLOW_TEXTURES[i]);
        heart = models.bakeLayer(HEART);
        fungi = models.bakeLayer(FUNGI);
        flesh = models.bakeLayer(FLESH);
        cleaver = models.bakeLayer(CLEAVER);
        claws = models.bakeLayer(CLAWS);
        growths = models.bakeLayer(GROWTHS);
        wing = models.bakeLayer(WING);
        tentacle = models.bakeLayer(TENTACLE);
        maw = models.bakeLayer(MAW);
    }

    static void bake(EntityModelSet models) { baked = new MutationModels(models); }

    static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {
        // Just above the second layer of a skin, and the flesh above all the chitin
        event.registerLayerDefinition(CHITIN, () -> hull(0.29F, 0.56F));
        event.registerLayerDefinition(HEART, MutationModels::heart);
        event.registerLayerDefinition(FUNGI, MutationModels::fungi);
        event.registerLayerDefinition(FLESH, () -> hull(0.56F, 0.74F));
        event.registerLayerDefinition(CLEAVER, MutationModels::cleaver);
        event.registerLayerDefinition(CLAWS, MutationModels::claws);
        event.registerLayerDefinition(GROWTHS, MutationModels::growths);
        event.registerLayerDefinition(WING, MutationModels::wing);
        event.registerLayerDefinition(TENTACLE, MutationModels::tentacle);
        event.registerLayerDefinition(MAW, MutationModels::maw);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/entity/mutation/" + name + ".png");
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "mutation_" + name), "main");
    }

    private static ResourceLocation[] frames(String name) {
        ResourceLocation[] frames = new ResourceLocation[12];
        for (int i = 1; i < frames.length; i++) frames[i] = texture(name + i);
        return frames;
    }

    /** A second skin around the whole body, laid out like a player skin. The slim arm has a place of its own below the wide one. */
    public static LayerDefinition hull(float grow, float growHead) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation all = new CubeDeformation(grow);
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F, new CubeDeformation(growHead)), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-4F, 0F, -2F, 8F, 12F, 4F, all), PartPose.ZERO);
        root.addOrReplaceChild("arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4F, 12F, 4F, all), PartPose.ZERO);
        root.addOrReplaceChild("slim_arm", CubeListBuilder.create()
                .texOffs(40, 32).addBox(-2F, -2F, -2F, 3F, 12F, 4F, all), PartPose.ZERO);
        root.addOrReplaceChild("leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2F, 0F, -2F, 4F, 12F, 4F, all), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Half heart, half mushroom. Its back lies on the origin and it looks to the front. */
    public static LayerDefinition heart() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -2.7F, -2.6F, 3F, 2.2F, 2.4F)
                .texOffs(12, 0).addBox(0F, -2.4F, -2.5F, 2.8F, 2F, 2.2F)
                .texOffs(24, 0).addBox(-2.4F, -3.3F, -2.1F, 2F, 0.8F, 1.6F)
                .texOffs(0, 5).addBox(-3.4F, -0.7F, -3F, 6.6F, 1F, 3F), PartPose.rotation(0.12F, 0F, 0.05F));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(20, 5).addBox(-2.1F, 0.2F, -2.4F, 4F, 2F, 2.4F)
                .texOffs(34, 5).addBox(-1.3F, 2.1F, -1.9F, 2.8F, 1.6F, 1.8F)
                .texOffs(44, 5).addBox(-0.5F, 3.6F, -1.4F, 1.4F, 1.4F, 1.2F), PartPose.ZERO);
        // Arteries that end as small mushrooms
        for (int i = 0; i < 2; i++) {
            root.addOrReplaceChild("artery_" + i, CubeListBuilder.create()
                    .texOffs(34, 0).addBox(-0.5F, -1.6F, -0.5F, 1F, 1.6F, 1F)
                    .texOffs(40, 0).addBox(-0.9F, -2.1F, -0.9F, 1.8F, 0.8F, 1.8F), i == 0
                    ? PartPose.offsetAndRotation(0.1F, -2.3F, -1F, 0.35F, 0F, 0.2F) : PartPose.offsetAndRotation(2.1F, -2.1F, -1F, 0.3F, 0F, 0.75F));
        }
        // Roots that hold it in the chitin
        float[] angles = {-2.2F, -1.15F, -0.55F, 0.6F, 1.25F, 2.15F};
        for (int i = 0; i < angles.length; i++) {
            root.addOrReplaceChild("root_" + i, CubeListBuilder.create()
                    .texOffs(50, 5).addBox(-0.35F, 1F, -0.75F, 0.7F, 4F, 0.5F), PartPose.offsetAndRotation(0F, 0.4F, 0F, 0F, 0F, angles[i]));
        }
        return LayerDefinition.create(mesh, 64, 16);
    }

    /** The fungi on the chitin. They stand on the origin and grow up, the shelves grow out to the front. */
    public static LayerDefinition fungi() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("mushroom", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5F, -2F, -0.5F, 1F, 2F, 1F)
                .texOffs(0, 4).addBox(-1.5F, -2.7F, -1.5F, 3F, 1F, 3F)
                .texOffs(12, 4).addBox(-1F, -3.3F, -1F, 2F, 1F, 2F), PartPose.ZERO);
        root.addOrReplaceChild("bulb", CubeListBuilder.create()
                .texOffs(4, 0).addBox(-0.5F, -2F, -0.5F, 1F, 2F, 1F, new CubeDeformation(-0.1F, 0F, -0.1F))
                .texOffs(8, 0).addBox(-1F, -3.4F, -1F, 2F, 2F, 2F, new CubeDeformation(-0.15F)), PartPose.ZERO);
        root.addOrReplaceChild("shelf", CubeListBuilder.create()
                .texOffs(0, 9).addBox(-2F, 0F, -2F, 4F, 1F, 2F, new CubeDeformation(0F, -0.2F, 0F))
                .texOffs(12, 9).addBox(-1.9F, 1.5F, -1.6F, 3F, 1F, 2F, new CubeDeformation(0F, -0.25F, 0F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 16);
    }

    public static LayerDefinition cleaver() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition arm = root.addOrReplaceChild("arm", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, 2F, -2F, 4F, 8F, 4F, new CubeDeformation(0.35F)), PartPose.offset(0F, 0F, 0F));
        PartDefinition spur = arm.addOrReplaceChild("spur", CubeListBuilder.create()
                .texOffs(48, 31).addBox(-0.75F, 0F, -0.75F, 1.5F, 4F, 1.5F), PartPose.offsetAndRotation(-1F, 5.5F, -1.8F, -2.7053F, 0F, 0F));
        spur.addOrReplaceChild("spur_tip", CubeListBuilder.create()
                .texOffs(30, 39).addBox(-0.5F, 0F, -0.5F, 1F, 3.5F, 1F), PartPose.offsetAndRotation(0F, 3.6F, 0F, -0.384F, 0F, 0F));
        PartDefinition blade = arm.addOrReplaceChild("blade", CubeListBuilder.create()
                .texOffs(36, 12).addBox(-1.9F, -0.6F, -3F, 3.8F, 2.2F, 6F), PartPose.offsetAndRotation(-1F, 8.5F, 0F, -0.7854F, 0F, 0F));
        PartDefinition blade1 = blade.addOrReplaceChild("blade_1", CubeListBuilder.create()
                .texOffs(38, 0).addBox(-1.3F, 0F, -3.6F, 2.6F, 3.6F, 7F)
                .texOffs(0, 23).addBox(-1.55F, 3.15F, -3.25F, 3.1F, 0.9F, 6.8F), PartPose.offsetAndRotation(0F, 1.2F, 0F, 0.0524F, 0F, 0F));
        blade1.addOrReplaceChild("tooth_1_1", CubeListBuilder.create()
                .texOffs(40, 39).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 2.2F), PartPose.offsetAndRotation(0F, 0.4F, 3.1F, 0.2443F, 0F, 0F));
        blade1.addOrReplaceChild("tooth_1_2", CubeListBuilder.create()
                .texOffs(16, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.6F), PartPose.offsetAndRotation(0F, 2F, 3.1F, 0.2443F, 0F, 0F));
        PartDefinition blade2 = blade1.addOrReplaceChild("blade_2", CubeListBuilder.create()
                .texOffs(16, 0).addBox(-1.2F, 0F, -3.5F, 2.4F, 3.6F, 7.2F)
                .texOffs(22, 23).addBox(-1.45F, 3.15F, -3.15F, 2.9F, 0.9F, 7F), PartPose.offsetAndRotation(0F, 3.5F, 0.15F, 0.1134F, 0F, 0F));
        blade2.addOrReplaceChild("tooth_2_1", CubeListBuilder.create()
                .texOffs(48, 39).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 2.2F), PartPose.offsetAndRotation(0F, 0.4F, 3.4F, 0.2443F, 0F, 0F));
        blade2.addOrReplaceChild("tooth_2_2", CubeListBuilder.create()
                .texOffs(22, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.6F), PartPose.offsetAndRotation(0F, 2F, 3.4F, 0.2443F, 0F, 0F));
        PartDefinition blade3 = blade2.addOrReplaceChild("blade_3", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-1.05F, 0F, -3.1F, 2.1F, 3.4F, 6.6F)
                .texOffs(42, 23).addBox(-1.3F, 2.95F, -2.75F, 2.6F, 0.9F, 6.4F), PartPose.offsetAndRotation(0F, 3.5F, 0.15F, 0.1134F, 0F, 0F));
        blade3.addOrReplaceChild("tooth_3_1", CubeListBuilder.create()
                .texOffs(56, 39).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 2.2F), PartPose.offsetAndRotation(0F, 0.4F, 3.2F, 0.2443F, 0F, 0F));
        blade3.addOrReplaceChild("tooth_3_2", CubeListBuilder.create()
                .texOffs(28, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.6F), PartPose.offsetAndRotation(0F, 2F, 3.2F, 0.2443F, 0F, 0F));
        PartDefinition blade4 = blade3.addOrReplaceChild("blade_4", CubeListBuilder.create()
                .texOffs(20, 12).addBox(-0.9F, 0F, -2.6F, 1.8F, 3.2F, 5.6F)
                .texOffs(14, 31).addBox(-1.15F, 2.75F, -2.25F, 2.3F, 0.9F, 5.4F), PartPose.offsetAndRotation(0F, 3.3F, 0.15F, 0.1134F, 0F, 0F));
        blade4.addOrReplaceChild("tooth_4_1", CubeListBuilder.create()
                .texOffs(34, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.9F), PartPose.offsetAndRotation(0F, 0.4F, 2.7F, 0.2443F, 0F, 0F));
        blade4.addOrReplaceChild("tooth_4_2", CubeListBuilder.create()
                .texOffs(40, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.3F), PartPose.offsetAndRotation(0F, 2F, 2.7F, 0.2443F, 0F, 0F));
        PartDefinition blade5 = blade4.addOrReplaceChild("blade_5", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-0.7F, 0F, -2.1F, 1.4F, 3F, 4.4F)
                .texOffs(0, 39).addBox(-0.95F, 2.55F, -1.75F, 1.9F, 0.9F, 4.2F), PartPose.offsetAndRotation(0F, 3.1F, 0.15F, 0.1134F, 0F, 0F));
        blade5.addOrReplaceChild("tooth_5_1", CubeListBuilder.create()
                .texOffs(46, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.9F), PartPose.offsetAndRotation(0F, 0.4F, 2F, 0.2443F, 0F, 0F));
        blade5.addOrReplaceChild("tooth_5_2", CubeListBuilder.create()
                .texOffs(52, 45).addBox(-0.4F, 0F, 0F, 0.8F, 0.9F, 1.3F), PartPose.offsetAndRotation(0F, 2F, 2F, 0.2443F, 0F, 0F));
        PartDefinition blade6 = blade5.addOrReplaceChild("blade_6", CubeListBuilder.create()
                .texOffs(32, 31).addBox(-0.5F, 0F, -1.5F, 1F, 3.5F, 2.9F), PartPose.offsetAndRotation(0F, 2.9F, 0.15F, 0.1134F, 0F, 0F));
        PartDefinition bladeTip = blade6.addOrReplaceChild("blade_tip", CubeListBuilder.create()
                .texOffs(34, 39).addBox(-0.4F, 0F, -0.9F, 0.8F, 2.2F, 1.7F), PartPose.offsetAndRotation(0F, 3.4F, -0.5F, 0.1571F, 0F, 0F));
        bladeTip.addOrReplaceChild("blade_point", CubeListBuilder.create()
                .texOffs(0, 45).addBox(-0.25F, 0F, -0.6F, 0.5F, 2.2F, 0.9F), PartPose.offsetAndRotation(0F, 2.1F, -0.2F, 0.1571F, 0F, 0F));
        PartDefinition finger1 = blade.addOrReplaceChild("finger_1", CubeListBuilder.create()
                .texOffs(40, 31).addBox(-0.6F, 0F, -0.6F, 1.2F, 4.2F, 1.2F), PartPose.offsetAndRotation(-0.9F, 0.6F, 2.4F, 1.0123F, 0F, 0.0942F));
        finger1.addOrReplaceChild("finger_tip_1", CubeListBuilder.create()
                .texOffs(4, 45).addBox(-0.45F, 0F, -0.45F, 0.9F, 2.6F, 0.9F), PartPose.offsetAndRotation(0F, 3.9F, 0F, -0.6632F, 0F, 0F));
        PartDefinition finger2 = blade.addOrReplaceChild("finger_2", CubeListBuilder.create()
                .texOffs(14, 39).addBox(-0.6F, 0F, -0.6F, 1.2F, 3.8F, 1.2F), PartPose.offsetAndRotation(0.9F, -0.4F, 2.4F, 1.2915F, 0F, -0.0942F));
        finger2.addOrReplaceChild("finger_tip_2", CubeListBuilder.create()
                .texOffs(8, 45).addBox(-0.45F, 0F, -0.45F, 0.9F, 2.6F, 0.9F), PartPose.offsetAndRotation(0F, 3.5F, 0F, -0.6632F, 0F, 0F));
        PartDefinition finger3 = blade.addOrReplaceChild("finger_3", CubeListBuilder.create()
                .texOffs(22, 39).addBox(-0.6F, 0F, -0.6F, 1.2F, 3.2F, 1.2F), PartPose.offsetAndRotation(-0.3F, -1.6F, 2.4F, 1.6057F, 0F, 0.0314F));
        finger3.addOrReplaceChild("finger_tip_3", CubeListBuilder.create()
                .texOffs(12, 45).addBox(-0.45F, 0F, -0.45F, 0.9F, 2.6F, 0.9F), PartPose.offsetAndRotation(0F, 2.9F, 0F, -0.6632F, 0F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition claws() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition arm = root.addOrReplaceChild("arm", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, 3F, -2F, 4F, 7F, 4F, new CubeDeformation(0.35F)), PartPose.offset(0F, 0F, 0F));
        PartDefinition hand = arm.addOrReplaceChild("hand", CubeListBuilder.create()
                .texOffs(16, 0).addBox(-2.6F, 6.2F, -2.2F, 1F, 3.6F, 4.4F)
                .texOffs(28, 0).addBox(-1.6F, 5.2F, -2.9F, 3.2F, 3.2F, 1F), PartPose.offsetAndRotation(-1F, 0F, 0F, 0F, 1.5708F, 0F));
        PartDefinition finger1 = hand.addOrReplaceChild("finger_1", CubeListBuilder.create()
                .texOffs(38, 0).addBox(-0.75F, 0F, -0.75F, 1.5F, 2.8F, 1.5F), PartPose.offsetAndRotation(-1.4F, 9.8F, -1.2F, -0.2094F, 0F, 0.1396F));
        PartDefinition claw1 = finger1.addOrReplaceChild("claw_1", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-0.5F, 0F, -0.55F, 1F, 2.6F, 1.1F), PartPose.offsetAndRotation(0F, 2.5F, 0F, 0.4189F, 0F, 0F));
        claw1.addOrReplaceChild("claw_tip_1", CubeListBuilder.create()
                .texOffs(28, 11).addBox(-0.3F, 0F, -0.4F, 0.6F, 2.2F, 0.8F), PartPose.offsetAndRotation(0F, 2.4F, 0F, 0.4538F, 0F, 0F));
        PartDefinition finger2 = hand.addOrReplaceChild("finger_2", CubeListBuilder.create()
                .texOffs(52, 0).addBox(-0.75F, 0F, -0.75F, 1.5F, 2.8F, 1.5F), PartPose.offsetAndRotation(0F, 9.8F, -1.5F, -0.2094F, 0F, 0F));
        PartDefinition claw2 = finger2.addOrReplaceChild("claw_2", CubeListBuilder.create()
                .texOffs(0, 11).addBox(-0.5F, 0F, -0.55F, 1F, 2.6F, 1.1F), PartPose.offsetAndRotation(0F, 2.5F, 0F, 0.4189F, 0F, 0F));
        claw2.addOrReplaceChild("claw_tip_2", CubeListBuilder.create()
                .texOffs(32, 11).addBox(-0.3F, 0F, -0.4F, 0.6F, 2.2F, 0.8F), PartPose.offsetAndRotation(0F, 2.4F, 0F, 0.4538F, 0F, 0F));
        PartDefinition finger3 = hand.addOrReplaceChild("finger_3", CubeListBuilder.create()
                .texOffs(6, 11).addBox(-0.75F, 0F, -0.75F, 1.5F, 2.8F, 1.5F), PartPose.offsetAndRotation(1.4F, 9.8F, -1.2F, -0.2094F, 0F, -0.1396F));
        PartDefinition claw3 = finger3.addOrReplaceChild("claw_3", CubeListBuilder.create()
                .texOffs(14, 11).addBox(-0.5F, 0F, -0.55F, 1F, 2.6F, 1.1F), PartPose.offsetAndRotation(0F, 2.5F, 0F, 0.4189F, 0F, 0F));
        claw3.addOrReplaceChild("claw_tip_3", CubeListBuilder.create()
                .texOffs(36, 11).addBox(-0.3F, 0F, -0.4F, 0.6F, 2.2F, 0.8F), PartPose.offsetAndRotation(0F, 2.4F, 0F, 0.4538F, 0F, 0F));
        PartDefinition thumb = hand.addOrReplaceChild("thumb", CubeListBuilder.create()
                .texOffs(20, 11).addBox(-0.7F, 0F, -0.7F, 1.4F, 2.2F, 1.4F), PartPose.offsetAndRotation(1.6F, 8.6F, 1.4F, 0.3142F, 0F, -0.5236F));
        thumb.addOrReplaceChild("thumb_claw", CubeListBuilder.create()
                .texOffs(40, 11).addBox(-0.45F, 0F, -0.5F, 0.9F, 2.8F, 1F), PartPose.offsetAndRotation(0F, 2F, 0F, -0.1745F, 0F, 0.5236F));
        return LayerDefinition.create(mesh, 64, 16);
    }

    public static LayerDefinition growths() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition spines = root.addOrReplaceChild("spines", CubeListBuilder.create(), PartPose.offset(0F, 0F, 0F));
        spines.addOrReplaceChild("spine_1", CubeListBuilder.create()
                .texOffs(30, 9).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(10, 9).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 3.4F), PartPose.offsetAndRotation(-2.4F, 2.2F, 1.9F, -0.6109F, 0.2443F, 0F));
        spines.addOrReplaceChild("spine_2", CubeListBuilder.create()
                .texOffs(38, 9).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(46, 9).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 3F), PartPose.offsetAndRotation(2.2F, 1.6F, 1.9F, -0.6632F, -0.2094F, 0F));
        spines.addOrReplaceChild("spine_3", CubeListBuilder.create()
                .texOffs(54, 9).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(0, 16).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 2.6F), PartPose.offsetAndRotation(-1.2F, 5F, 1.9F, -0.384F, 0.1396F, 0F));
        spines.addOrReplaceChild("spine_4", CubeListBuilder.create()
                .texOffs(8, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(20, 9).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 3.2F), PartPose.offsetAndRotation(2F, 5.8F, 1.9F, -0.3142F, -0.1745F, 0F));
        spines.addOrReplaceChild("spine_5", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(24, 16).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 2.4F), PartPose.offsetAndRotation(-2.6F, 8.2F, 1.9F, -0.1745F, 0.2094F, 0F));
        spines.addOrReplaceChild("spine_6", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-1F, -1F, -0.3F, 2F, 2F, 1.6F)
                .texOffs(48, 16).addBox(-0.45F, -0.45F, 1.2F, 0.9F, 0.9F, 2F), PartPose.offsetAndRotation(1F, 9.4F, 1.9F, -0.1047F, -0.0698F, 0F));
        root.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(36, 0).addBox(-4F, 1F, -2F, 8F, 3F, 4F, new CubeDeformation(0.42F))
                .texOffs(0, 20).addBox(-3F, 4.6F, -2.75F, 6F, 1.6F, 1F)
                .texOffs(14, 20).addBox(-2.6F, 6.8F, -2.65F, 5.2F, 1.6F, 1F), PartPose.offset(0F, 0F, 0F));
        root.addOrReplaceChild("shoulder", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -2.6F, -2.5F, 4.6F, 3.6F, 5F, new CubeDeformation(0.1F))
                .texOffs(0, 9).addBox(-4.2F, -1.8F, -1.6F, 1F, 2.2F, 3.2F), PartPose.offset(0F, 0F, 0F));
        root.addOrReplaceChild("leg", CubeListBuilder.create()
                .texOffs(20, 0).addBox(-2F, 6F, -2F, 4F, 5F, 4F, new CubeDeformation(0.42F))
                .texOffs(40, 16).addBox(-1.4F, 3.4F, -2.7F, 2.8F, 3F, 1F), PartPose.offset(0F, 0F, 0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition wing() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition wing = root.addOrReplaceChild("wing", CubeListBuilder.create()
                .texOffs(40, 0).addBox(-0.8F, -0.8F, -0.8F, 9F, 1.6F, 1.6F)
                .texOffs(0, 0).addBox(0F, 0.5F, 0F, 8F, 15F, 0F), PartPose.offset(1.6F, 2.2F, 2F));
        PartDefinition outer = wing.addOrReplaceChild("outer", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-0.5F, -0.6F, -0.6F, 12F, 1.2F, 1.2F)
                .texOffs(16, 0).addBox(0F, 0.5F, 0F, 12F, 15F, 0F), PartPose.offset(8F, 0F, 0F));
        outer.addOrReplaceChild("hook", CubeListBuilder.create()
                .texOffs(28, 15).addBox(0F, -0.4F, -0.4F, 3.2F, 0.8F, 0.8F), PartPose.offsetAndRotation(11.3F, 0F, 0F, 0F, 0F, 0.6109F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** A mouth in the chest that opens sideways like a trap. Its middle is the origin, the jaws are closed at rest. */
    public static LayerDefinition maw() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("throat", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -3F, -0.15F, 6F, 6F, 1F)
                .texOffs(0, 7).addBox(-2F, -4.5F, -0.15F, 4F, 1.5F, 1F)
                .texOffs(0, 7).addBox(-2F, 3F, -0.15F, 4F, 1.5F, 1F), PartPose.ZERO);
        for (int side : new int[]{1, -1}) {
            int u = side > 0 ? 14 : 22;
            CubeListBuilder jaw = CubeListBuilder.create()
                    .texOffs(u, 0).addBox(side > 0 ? -3F : 0F, -3F, -1.1F, 3F, 6F, 1F)
                    .texOffs(u, 7).addBox(side > 0 ? -3F : 1F, -4.5F, -1.1F, 2F, 1.5F, 1F)
                    .texOffs(u, 7).addBox(side > 0 ? -3F : 1F, 3F, -1.1F, 2F, 1.5F, 1F);
            // The fangs of one side close over the lip of the other, between its own
            for (int i = 0; i < 4; i++) {
                float y = (side > 0 ? -3.9F : -2.9F) + i * 2F;
                float length = i == 0 && side > 0 || i == 3 && side < 0 ? 0.7F : 1.1F;
                jaw.texOffs(0, 12).addBox(side > 0 ? -3F - length : 2.4F, y, -1.6F, length + 0.6F, 0.9F, 0.8F);
                jaw.texOffs(8, 12).addBox(side > 0 ? -3F - length * 1.8F : 3F + length, y + 0.25F, -1.45F, length * 0.8F, 0.4F, 0.5F);
            }
            root.addOrReplaceChild(side > 0 ? "left" : "right", jaw, PartPose.offset(side * 3F, 0F, 0F));
        }
        return LayerDefinition.create(mesh, 32, 16);
    }

    public static LayerDefinition tentacle() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("segment", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5F, 0F, -1.5F, 3F, 4F, 3F), PartPose.offset(0F, 0F, 0F));
        root.addOrReplaceChild("tip", CubeListBuilder.create()
                .texOffs(12, 0).addBox(-1F, 0F, -1F, 2F, 3F, 2F)
                .texOffs(20, 0).addBox(-0.5F, 3F, -0.5F, 1F, 2F, 1F), PartPose.offset(0F, 0F, 0F));
        return LayerDefinition.create(mesh, 32, 8);
    }
}
