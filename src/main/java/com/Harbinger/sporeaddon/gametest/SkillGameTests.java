package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.Cocoon;
import com.Harbinger.sporeaddon.mutation.skill.GroundSlam;
import com.Harbinger.sporeaddon.mutation.skill.Harpoon;
import com.Harbinger.sporeaddon.mutation.skill.Heartbeat;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.mutation.skill.SkillEvents;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

/** Harpoon, cocoon, heartbeat and ground slam. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class SkillGameTests {
    private static final String EMPTY = "gametest_empty";

    private static FakePlayer player(GameTestHelper helper, BlockPos pos, Mutation... mutations) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "skilled"));
        player.moveTo(helper.absolutePos(pos).getBottomCenter());
        player.setOnGround(true);
        SymbiosisData data = new SymbiosisData(true, 0, 0, Map.of(), Map.of());
        for (Mutation mutation : mutations) data = data.withMutation(mutation.id, mutation.maxLevel);
        Symbiosis.set(player, data);
        return player;
    }

    private static void look(FakePlayer player, Vec3 at) { player.lookAt(EntityAnchorArgument.Anchor.EYES, at); }

    private static void ticks(FakePlayer player, int count) { for (int i = 0; i < count; i++) SkillEvents.tick(player); }

    @GameTest(template = EMPTY)
    public static void harpoonPullsLightMobs(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 1), Mutation.HARPOON);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 7));
        look(player, husk.getBoundingBox().getCenter());
        helper.assertTrue(Harpoon.fire(player), "did not catch");
        helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "no damage");
        ticks(player, 1);
        helper.assertTrue(husk.getDeltaMovement().z < -0.5, "not pulled to the player: " + husk.getDeltaMovement());
        helper.assertTrue(Mutations.state(player).remaining(Mutation.HARPOON.id, helper.getLevel().getGameTime()) > 0, "no cooldown");
        helper.assertTrue(!Harpoon.fire(player), "fires twice");
        husk.moveTo(player.position().add(0, 0, 1));
        ticks(player, 1);
        helper.assertTrue(!Harpoon.isHooked(player), "does not let go");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void harpoonHooksBlocksAndLeavesPets(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 1), Mutation.HARPOON);
        for (int y = 2; y < 6; y++) helper.setBlock(4, y, 8, Blocks.STONE);
        look(player, helper.absoluteVec(new Vec3(4.5, 4.5, 8)));
        helper.assertTrue(Harpoon.fire(player), "no hold on a wall");
        ticks(player, 5);
        helper.assertTrue(Harpoon.isHooked(player), "let go at once");
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 3.6, 7.2)));
        ticks(player, Harpoon.WAIT + 1);
        helper.assertTrue(!Harpoon.isHooked(player), "does not let go at the wall");

        FakePlayer owner = player(helper, new BlockPos(1, 2, 1), Mutation.HARPOON);
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(1, 2, 6));
        wolf.tame(owner);
        look(owner, wolf.getBoundingBox().getCenter());
        float health = wolf.getHealth();
        Harpoon.fire(owner);
        helper.assertTrue(wolf.getHealth() == health, "hurts a pet");

        Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(7, 2, 4));
        helper.assertTrue(!Harpoon.isLight(golem), "a golem is light");
        helper.succeed();
    }

    /** The blocks of a ship stand far away, the tentacle has to hold where they are seen and let go if the ship is no more. */
    @GameTest(template = EMPTY, batch = "ship")
    public static void harpoonHoldsOnShips(GameTestHelper helper) throws ReflectiveOperationException {
        FakePlayer player = player(helper, new BlockPos(4, 2, 1), Mutation.HARPOON);
        for (BlockPos pos : BlockPos.betweenClosed(3, 2, 7, 5, 4, 7)) helper.setBlock(pos, Blocks.STONE);
        Object ship = DefenceGameTests.assemble(helper, new BlockPos(3, 2, 7), new BlockPos(5, 4, 7));
        helper.runAfterDelay(3, () -> {
            look(player, helper.absoluteVec(new Vec3(4.5, 3.2, 7)));
            helper.assertTrue(Harpoon.fire(player), "no hold on a ship");
            ticks(player, 3);
            helper.assertTrue(Harpoon.isHooked(player), "let go of the ship at once");
            try {
                Class<?> reason = Class.forName("dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason"), type = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                // Not getMethod: it would look at all methods, and some of them exist only on the client
                var lookup = java.lang.invoke.MethodHandles.publicLookup();
                Object container = lookup.findStatic(type, "getContainer", java.lang.invoke.MethodType.methodType(type, net.minecraft.world.level.Level.class))
                        .invoke((net.minecraft.world.level.Level) helper.getLevel());
                lookup.findVirtual(type, "removeSubLevel", java.lang.invoke.MethodType.methodType(void.class, Class.forName("dev.ryanhcode.sable.sublevel.SubLevel"), reason))
                        .invoke(container, ship, reason.getField("REMOVED").get(null));
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
            ticks(player, 1);
            helper.assertTrue(!Harpoon.isHooked(player), "still holds a ship that is gone");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void cocoonGivesDamageBack(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 4), Mutation.COCOON, Mutation.CHITIN);
        Mob near = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 6));
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 4));
        wolf.tame(player);
        helper.assertTrue(Cocoon.close(player) && Cocoon.isIn(player), "does not close");
        float through = Cocoon.absorb(player, 10);
        helper.assertTrue(Math.abs(through - 10 * (1 - Cocoon.absorbs(3))) < 0.01, "let through " + through);
        // Nothing else works inside
        MutationAbilities.use(player, new MutationNetwork.AbilityRequest(MutationNetwork.Ability.HEARTBEAT, (byte) 0, (byte) 0));
        helper.assertTrue(Cocoon.open(player) == 1, "the scutes missed");
        helper.assertTrue(near.getHealth() < near.getMaxHealth(), "no damage");
        helper.assertTrue(wolf.getHealth() == wolf.getMaxHealth(), "hurts a pet");
        helper.assertTrue(!Mutations.has(player, Mutation.CHITIN), "the chitin is still there");
        helper.assertTrue(!Cocoon.close(player), "closes without chitin");
        helper.assertTrue(Cocoon.damage(1, 1000) == SkillConfig.COCOON_MAX_DAMAGE.get(), "no limit");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void untouchedCocoonKeepsChitin(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 4), Mutation.COCOON, Mutation.CHITIN);
        Mob near = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 6));
        helper.assertTrue(Cocoon.close(player), "does not close");
        ticks(player, SkillConfig.COCOON_TIME.get());
        helper.assertTrue(!Cocoon.isIn(player), "never opens");
        helper.assertTrue(Mutations.has(player, Mutation.CHITIN), "chitin lost for nothing");
        helper.assertTrue(near.getHealth() == near.getMaxHealth(), "damage out of nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void slamThrowsARowUp(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 0), Mutation.GROUND_SLAM, Mutation.CLEAVER_ARM);
        Mob front = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 4));
        Mob beside = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 4));
        player.setYRot(0);
        helper.assertTrue(!GroundSlam.slam(player), "works without the cleaver");
        Mutations.setState(player, Mutations.state(player).withCleaver(true));
        helper.assertTrue(GroundSlam.slam(player), "does not slam");
        ticks(player, 8);
        helper.assertTrue(front.isDeadOrDying() || front.getHealth() < front.getMaxHealth(), "no damage in front");
        helper.assertTrue(front.getDeltaMovement().y > 0.3, "not thrown up: " + front.getDeltaMovement());
        helper.assertTrue(beside.getHealth() == beside.getMaxHealth(), "hits beside the row");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, 4)).is(Blocks.STONE), "breaks the ground");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void heartbeatKnowsPreyAndCosts(GameTestHelper helper) {
        FakePlayer player = player(helper, new BlockPos(4, 2, 1), Mutation.HEARTBEAT, Mutation.DEVOURER);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 6));
        helper.assertTrue(!Heartbeat.isPrey(player, husk), "a healthy husk is prey");
        husk.setHealth(1);
        helper.assertTrue(Heartbeat.isPrey(player, husk), "a dying husk is no prey");
        float before = player.getFoodData().getExhaustionLevel();
        helper.assertTrue(Heartbeat.pulse(player), "no pulse");
        helper.assertTrue(player.getFoodData().getExhaustionLevel() > before, "costs nothing");
        helper.assertTrue(!Heartbeat.pulse(player), "no cooldown");
        helper.succeed();
    }

    /** New active skills must not speed the devourer's hunger up. */
    @GameTest(template = EMPTY)
    public static void skillsDoNotMakeHungry(GameTestHelper helper) {
        FakePlayer plain = player(helper, new BlockPos(4, 2, 4), Mutation.DEVOURER);
        FakePlayer skilled = player(helper, new BlockPos(4, 2, 4), Mutation.DEVOURER, Mutation.OFFSPRING, Mutation.FLESH_MEMORY, Mutation.HARPOON,
                Mutation.COCOON, Mutation.HEARTBEAT, Mutation.GROUND_SLAM);
        helper.assertTrue(Devourer.levels(Symbiosis.get(plain)) == Devourer.levels(Symbiosis.get(skilled)), "the skills count as devourer levels");
        helper.succeed();
    }
}
