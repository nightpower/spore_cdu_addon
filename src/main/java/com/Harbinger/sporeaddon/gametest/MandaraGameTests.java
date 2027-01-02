package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.devourer.Food;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.mutation.skill.SkillEvents;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

/** The flower that turns infected mobs. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class MandaraGameTests {
    private static final String EMPTY = "gametest_empty";

    /** With a flower that opens on its own, like with the key held. */
    private static FakePlayer player(GameTestHelper helper, int level, Mutation... more) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            helper.setBlock(x, 1, z, Blocks.STONE);
            // Nobody leaves, and nobody else's spores come in
            if (x == 0 || z == 0 || x == 8 || z == 8) for (int y = 2; y < 5; y++) helper.setBlock(x, y, z, Blocks.STONE);
        }
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "gardener"));
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
        SymbiosisData data = new SymbiosisData(true, 0, 0, Map.of(), Map.of()).withMutation(Mutation.MANDARA.id, level);
        for (Mutation mutation : more) data = data.withMutation(mutation.id, mutation.maxLevel);
        Symbiosis.set(player, data);
        helper.onEachTick(() -> SkillEvents.tick(player));
        return player;
    }

    private static Infected infected(GameTestHelper helper, int x, int z) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("spore:inf_human"));
        Infected mob = (Infected) helper.spawn(type, new BlockPos(x, 2, z));
        mob.setPersistenceRequired();
        return mob;
    }

    private static int opened() { return SkillConfig.MANDARA_OPENING.get() + 2; }

    @GameTest(template = EMPTY, batch = "mandara", timeoutTicks = 300)
    public static void mandaraNeedsToBeHeld(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        Infected mob = infected(helper, 2, 2);
        mob.setNoAi(true);
        helper.assertTrue(Mandara.start(player), "does not start");
        helper.assertTrue(!Mandara.start(player), "starts twice");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!Mandara.isOpen(player), "opens too early");
            Mandara.stop(player);
        });
        helper.runAfterDelay(opened() + 20, () -> {
            helper.assertTrue(!Mandara.isOpen(player) && !Mandara.isFlowered(mob), "opened without the key");
            helper.assertTrue(Mandara.start(player), "a bud that was let go costs the whole cooldown");
        });
        helper.runAfterDelay(2 * opened() + 24, () -> {
            Mandara.stop(player);
            helper.assertTrue(Mandara.isOpen(player), "an open flower closes with the key");
            helper.assertTrue(Mutations.state(player).remaining(Mutation.MANDARA.id, helper.getLevel().getGameTime()) > 2000, "no cooldown");
            helper.assertTrue(Mandara.isFlowered(mob), "no flower on the mob");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara2", timeoutTicks = 300)
    public static void mandaraTakesAsManyAsTheLevelAllows(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        for (int i = 0; i < 6; i++) infected(helper, 1 + i, 2).setNoAi(true);
        Infected boss = infected(helper, 4, 6);
        boss.setNoAi(true);
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 5));
        Mandara.start(player);
        helper.runAfterDelay(opened() + 8 * SkillConfig.MANDARA_PAUSE.get(), () -> {
            helper.assertTrue(Mandara.of(player).size() == Mandara.limit(1), "wrong number: " + Mandara.of(player).size());
            helper.assertTrue(!Mandara.isFlowered(boss), "a boss was taken over");
            helper.assertTrue(!Mandara.isFlowered(husk), "a mob without infection was taken over");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara10")
    public static void everyLevelAddsAMinuteAndABlock(GameTestHelper helper) {
        helper.assertTrue(Mutation.MANDARA.maxLevel == 5, "not five levels");
        for (int level = 1; level <= 5; level++) {
            helper.assertTrue(Mandara.ticks(level) == level * 1200, "wrong time at level " + level);
            helper.assertTrue(Mandara.radius(level) == 5 + level, "wrong radius at level " + level);
        }
        helper.succeed();
    }

    /** With its own will: it lets go of the player and turns against its like. */
    @GameTest(template = EMPTY, batch = "mandara3", timeoutTicks = 400)
    public static void floweredMobsFightForThePlayer(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        Infected friend = infected(helper, 3, 3);
        friend.setTarget(player);
        Mandara.start(player);
        Infected[] enemy = new Infected[1];
        helper.runAfterDelay(opened() + 12, () -> {
            helper.assertTrue(Mandara.isOwnedBy(friend, player), "not taken over");
            friend.setTarget(player);
            helper.assertTrue(friend.getTarget() != player, "still wants the player");
            float health = player.getHealth(), own = friend.getHealth();
            friend.doHurtTarget(player);
            friend.hurt(helper.getLevel().damageSources().playerAttack(player), 3);
            helper.assertTrue(player.getHealth() == health && friend.getHealth() == own, "they hurt each other");
            enemy[0] = infected(helper, 6, 6);
            // Too strong to be taken over and to die at once
            enemy[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(150);
            enemy[0].setHealth(150);
            enemy[0].setNoAi(true);
        });
        helper.runAfterDelay(opened() + 20, () -> helper.succeedWhen(() -> {
            helper.assertTrue(enemy[0] != null && enemy[0].getHealth() < 150, "does not fight");
            helper.assertTrue(friend.getTarget() == enemy[0], "fights somebody else");
        }));
    }

    @GameTest(template = EMPTY, batch = "mandara4", timeoutTicks = 300)
    public static void theBaitDrawsEnemiesAway(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        Infected friend = infected(helper, 3, 3);
        friend.setNoAi(true);
        Mandara.start(player);
        helper.runAfterDelay(opened() + 12, () -> {
            Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 5));
            husk.setTarget(player);
            friend.doHurtTarget(husk);
            helper.assertTrue(husk.getTarget() == friend, "still after the player");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara5", timeoutTicks = 300)
    public static void floweredMobsLeaveNothingButOneFlower(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        double spread = SkillConfig.MANDARA_SPREAD.get();
        SkillConfig.MANDARA_SPREAD.set(1.0);
        Infected first = infected(helper, 4, 2);
        first.setNoAi(true);
        Mandara.start(player);
        helper.runAfterDelay(opened() + 12, () -> {
            try {
                helper.assertTrue(Mandara.isFlowered(first), "not taken over");
                Infected second = infected(helper, 4, 1), third = infected(helper, 5, 1);
                second.setNoAi(true);
                third.setNoAi(true);
                first.setLastHurtByPlayer(player);
                first.hurt(helper.getLevel().damageSources().generic(), 1000);
                helper.assertTrue(first.isRemoved(), "still there");
                helper.assertTrue(Mandara.isFlowered(second) != Mandara.isFlowered(third), "the flower did not go on to one other mob");
                Infected heir = Mandara.isFlowered(second) ? second : third, last = heir == second ? third : second;
                heir.hurt(helper.getLevel().damageSources().generic(), 1000);
                helper.assertTrue(heir.isRemoved() && !Mandara.isFlowered(last), "the flower goes on for ever");
                last.discard();
                var area = player.getBoundingBox().inflate(5);
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "dropped loot");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, area).isEmpty(), "dropped experience");
            } finally {
                SkillConfig.MANDARA_SPREAD.set(spread);
            }
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara6", timeoutTicks = 400)
    public static void everythingWithersWithTheFlower(GameTestHelper helper) {
        int time = SkillConfig.MANDARA_TIME.get();
        SkillConfig.MANDARA_TIME.set(60);
        FakePlayer player = player(helper, 1);
        Infected mob = infected(helper, 3, 3);
        mob.setNoAi(true);
        Mandara.start(player);
        helper.runAfterDelay(opened() + 20, () -> {
            SkillConfig.MANDARA_TIME.set(time);
            helper.assertTrue(Mandara.isFlowered(mob) && mob.isAlive(), "not taken over");
        });
        helper.runAfterDelay(opened() + 80, () -> {
            helper.assertTrue(!Mandara.isOpen(player) && Mandara.bloom(player) == null || Mandara.bloom(player).isOver(helper.getLevel().getGameTime()), "still open");
            helper.assertTrue(mob.isRemoved(), "outlives the flower");
            long wait = Mutations.state(player).remaining(Mutation.MANDARA.id, helper.getLevel().getGameTime());
            helper.assertTrue(wait > SkillConfig.MANDARA_COOLDOWN.get() - 40 && wait <= SkillConfig.MANDARA_COOLDOWN.get(), "wrong cooldown: " + wait);
            helper.succeed();
        });
    }

    private static void lookAt(FakePlayer player, net.minecraft.world.phys.Vec3 at) {
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
    }

    @GameTest(template = EMPTY, batch = "mandara8", timeoutTicks = 400)
    public static void thePackTakesOrders(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        Infected friend = infected(helper, 3, 5);
        Mandara.start(player);
        var spot = helper.absolutePos(new BlockPos(1, 2, 1)).getBottomCenter();
        Mob[] cow = new Mob[1];
        helper.runAfterDelay(opened() + 12, () -> {
            helper.assertTrue(Mandara.isOwnedBy(friend, player), "not taken over");
            // The mob stands still from now on, so that nothing walks into the line of sight
            lookAt(player, spot);
            helper.assertTrue(Mandara.command(player) == Mandara.Command.HOLD, "does not hold the place");
        });
        helper.runAfterDelay(opened() + 92, () -> {
            helper.assertTrue(friend.position().distanceTo(spot) < 3.5, "did not go there: " + friend.position().distanceTo(spot));
            cow[0] = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 6));
            cow[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            cow[0].setHealth(200);
            helper.assertTrue(friend.getTarget() == null, "attacks without an order");
            lookAt(player, cow[0].getBoundingBox().getCenter());
            helper.assertTrue(Mandara.command(player) == Mandara.Command.ATTACK && friend.getTarget() == cow[0], "does not attack");
        });
        helper.runAfterDelay(opened() + 180, () -> {
            helper.assertTrue(cow[0].getHealth() < 200, "never hit the target");
            player.setShiftKeyDown(true);
            helper.assertTrue(Mandara.command(player) == Mandara.Command.FOLLOW && friend.getTarget() == null, "does not come back");
            player.setShiftKeyDown(false);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara9", timeoutTicks = 200)
    public static void thePackRefusesPetsAndPlayers(GameTestHelper helper) {
        FakePlayer player = player(helper, 1);
        Mandara.start(player);
        helper.runAfterDelay(opened() + 2, () -> {
            helper.assertTrue(Mandara.command(player) == Mandara.Command.NOBODY, "orders without a pack");
            infected(helper, 2, 6).setNoAi(true);
        });
        helper.runAfterDelay(opened() + 24, () -> {
            var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 4));
            wolf.setOwnerUUID(UUID.randomUUID());
            lookAt(player, wolf.getBoundingBox().getCenter());
            helper.assertTrue(Mandara.command(player) == Mandara.Command.REFUSED, "attacks a pet");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "mandara7", timeoutTicks = 300)
    public static void floweredMobsAreHalfAMeal(GameTestHelper helper) {
        FakePlayer player = player(helper, 1, Mutation.DEVOURER, Mutation.TENTACLE, Mutation.HUNGER_BURST);
        Infected mob = infected(helper, 4, 6);
        mob.setNoAi(true);
        Mandara.start(player);
        helper.runAfterDelay(opened() + 12, () -> {
            helper.assertTrue(Mandara.isOwnedBy(mob, player), "not taken over");
            helper.assertTrue(Devourer.isWeakEnough(player, mob), "has to be weakened first");
            helper.assertTrue(!Tentacle.canAbsorb(player, mob), "can be absorbed for DNA");
            Devourer.set(player, Devourer.get(player).withHunger(0.1));
            SymbiosisData before = Symbiosis.get(player);
            Tentacle.swallow(player, mob, player.getRandom());
            double gained = Devourer.get(player).hunger() - 0.1, wanted = Food.HOSTILE.satiety() / 2;
            helper.assertTrue(Math.abs(gained - wanted) < 0.001, "gave " + gained + " instead of " + wanted);
            helper.assertTrue(Symbiosis.get(player).dna().equals(before.dna()), "gave DNA");
            helper.assertTrue(mob.isRemoved(), "still there");
            helper.succeed();
        });
    }
}
