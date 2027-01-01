package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.FleshMemory;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class FleshMemoryGameTests {
    private static final String EMPTY = "gametest_empty";

    private static FakePlayer player(GameTestHelper helper, int level, String... memories) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "memory"));
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 1)).getBottomCenter());
        Symbiosis.set(player, new SymbiosisData(true, 0, 0, Map.of(), Map.of()));
        if (level > 0) Symbiosis.set(player, Symbiosis.get(player).withMutation(Mutation.FLESH_MEMORY.id, level));
        Mutations.setState(player, Mutations.state(player).withMemories(List.of(memories)));
        return player;
    }

    private static <T extends Mob> T target(GameTestHelper helper, FakePlayer player, EntityType<T> type, int z) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos(4, 2, z));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, mob.getBoundingBox().getCenter());
        return mob;
    }

    private static List<String> memories(FakePlayer player) { return Mutations.state(player).memories(); }

    @GameTest(template = EMPTY)
    public static void memoryKnowsItsMobs(GameTestHelper helper) {
        Map<EntityType<? extends Mob>, FleshMemory.Ability> expected = Map.of(EntityType.CAVE_SPIDER, FleshMemory.Ability.WEB,
                EntityType.STRAY, FleshMemory.Ability.BONES, EntityType.CREEPER, FleshMemory.Ability.EXPLOSION,
                EntityType.ENDERMAN, FleshMemory.Ability.BLINK, EntityType.BLAZE, FleshMemory.Ability.FIRE,
                EntityType.GHAST, FleshMemory.Ability.FIRE, EntityType.WARDEN, FleshMemory.Ability.ROAR, EntityType.RAVAGER, FleshMemory.Ability.ROAR);
        expected.forEach((type, ability) -> helper.assertTrue(FleshMemory.of(type.create(helper.getLevel())) == ability, "wrong memory of " + type));
        helper.assertTrue(FleshMemory.of(Sentities.INF_HUMAN.get().create(helper.getLevel())) == FleshMemory.Ability.ACID, "infected without acid");
        helper.assertTrue(FleshMemory.of(EntityType.COW.create(helper.getLevel())) == null, "a cow can do nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void memoryForgetsTheOldest(GameTestHelper helper) {
        FakePlayer without = player(helper, 0), player = player(helper, 2);
        FleshMemory.remember(without, EntityType.CREEPER.create(helper.getLevel()));
        helper.assertTrue(memories(without).isEmpty(), "remembers without the mutation");
        for (EntityType<? extends Mob> type : List.of(EntityType.SPIDER, EntityType.COW, EntityType.SKELETON, EntityType.CREEPER)) {
            FleshMemory.remember(player, type.create(helper.getLevel()));
        }
        helper.assertTrue(memories(player).equals(List.of("bones", "explosion")), "wrong memories " + memories(player));
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void memoryExplosionSparesPetsAndBlocks(GameTestHelper helper) {
        FakePlayer player = player(helper, 3, "web", "explosion");
        Mob husk = target(helper, player, EntityType.HUSK, 3);
        Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(5, 2, 2));
        pet.tame(player);
        float health = pet.getHealth(), own = player.getHealth();
        helper.assertTrue(FleshMemory.use(player), "does not go off");
        helper.assertTrue(husk.getHealth() < 100, "the blast does nothing");
        helper.assertTrue(pet.getHealth() == health && player.getHealth() == own, "hurts friends");
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 1, 2));
        helper.assertTrue(memories(player).equals(List.of("web")), "the newest one has to go");
        helper.assertTrue(!FleshMemory.use(player), "no cooldown");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void memoryWebNeedsATarget(GameTestHelper helper) {
        FakePlayer player = player(helper, 1, "web");
        // Straight up, where no test nearby has a mob
        player.setXRot(-90);
        helper.assertTrue(!FleshMemory.use(player) && memories(player).size() == 1, "wasted on nothing");
        Mob husk = target(helper, player, EntityType.HUSK, 6);
        helper.assertTrue(FleshMemory.use(player) && memories(player).isEmpty(), "does not catch it");
        helper.assertTrue(husk.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the web does not hold");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void memorySpraysAndRoars(GameTestHelper helper) {
        FakePlayer acid = player(helper, 1, "acid"), fire = player(helper, 1, "fire"), roar = player(helper, 1, "roar");
        Mob husk = target(helper, acid, EntityType.HUSK, 4);
        fire.setXRot(acid.getXRot());
        fire.setYRot(acid.getYRot());
        helper.assertTrue(FleshMemory.use(acid) && husk.hasEffect(com.Harbinger.Spore.core.Seffects.CORROSION), "no acid");
        husk.invulnerableTime = 0;
        helper.assertTrue(FleshMemory.use(fire) && husk.isOnFire(), "no fire");
        helper.assertTrue(FleshMemory.use(roar) && husk.hasEffect(MobEffects.WEAKNESS), "no roar");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void memoryBonesCannotBeCollected(GameTestHelper helper) {
        FakePlayer player = player(helper, 1, "bones");
        player.setYRot(0);
        helper.assertTrue(FleshMemory.use(player), "no volley");
        List<Arrow> bones = helper.getLevel().getEntitiesOfClass(Arrow.class, player.getBoundingBox().inflate(3), arrow -> arrow.getOwner() == player);
        helper.assertTrue(bones.size() > 3 && bones.stream().allMatch(bone -> bone.pickup == AbstractArrow.Pickup.DISALLOWED), "wrong bones");
        bones.forEach(Arrow::discard);
        helper.succeed();
    }

    /** The teleport itself does nothing for a fake player, so only the place is checked. */
    @GameTest(template = EMPTY)
    public static void memoryBlinkFindsASafePlace(GameTestHelper helper) {
        FakePlayer player = player(helper, 1, "blink");
        for (int x = 2; x < 7; x++) for (int y = 2; y < 6; y++) helper.setBlock(x, y, 7, Blocks.STONE);
        player.setYRot(0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(4.5, 3, 7)));
        Vec3 spot = FleshMemory.blinkSpot(player);
        helper.assertTrue(spot != null, "no place in front of the wall");
        Vec3 inside = helper.relativeVec(spot);
        helper.assertTrue(inside.z > 4 && inside.z < 7 && Math.abs(inside.y - 2) < 0.1, "wrong place " + inside);
        player.setXRot(-90);
        helper.assertTrue(FleshMemory.blinkSpot(player) == null && !FleshMemory.use(player) && memories(player).size() == 1, "blinks into the sky");
        helper.succeed();
    }
}
