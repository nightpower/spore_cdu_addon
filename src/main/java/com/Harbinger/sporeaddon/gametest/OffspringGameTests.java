package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.devourer.DevourerState;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.mutation.skill.Offspring;
import com.Harbinger.sporeaddon.mutation.skill.OffspringEntity;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class OffspringGameTests {
    private static final String EMPTY = "gametest_empty";

    private static FakePlayer parent(GameTestHelper helper, int level) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "parent"));
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
        Symbiosis.set(player, new SymbiosisData(true, 0, 0, Map.of(), Map.of())
                .withMutation(Mutation.DEVOURER.id, 1).withMutation(Mutation.OFFSPRING.id, level));
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        return player;
    }

    /** Tears the next one off without waiting for the cooldown, and with the eyes on the sky so that none is taken in. */
    private static boolean tear(FakePlayer player) {
        Mutations.setState(player, Mutations.state(player).withReadyAt(Mutation.OFFSPRING.id, 0));
        player.setXRot(-90);
        return Offspring.use(player);
    }

    private static OffspringEntity only(GameTestHelper helper, FakePlayer player) {
        var children = Offspring.of(player);
        helper.assertTrue(children.size() == 1, "expected one, got " + children.size());
        return children.getFirst();
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.002, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = EMPTY)
    public static void offspringCostsHungerAndHasALimit(GameTestHelper helper) {
        FakePlayer player = parent(helper, 2);
        double cost = SkillConfig.OFFSPRING_COST.get();
        helper.assertTrue(tear(player) && tear(player), "could not tear one off");
        near(helper, Devourer.get(player).hunger(), 1 - 2 * cost, "price");
        helper.assertTrue(!tear(player) && Offspring.of(player).size() == 2, "more than the level allows");
        near(helper, Offspring.of(player).getFirst().getMaxHealth(),
                SkillConfig.grow(SkillConfig.OFFSPRING_HEALTH, SkillConfig.OFFSPRING_HEALTH_PER_LEVEL, 2), "health");

        Offspring.of(player).getFirst().discard();
        Devourer.set(player, DevourerState.NONE.withHunger(cost));
        helper.assertTrue(!tear(player), "the last of the hunger bar was given away");
        near(helper, Devourer.get(player).hunger(), cost, "refused for free");
        Offspring.of(player).forEach(OffspringEntity::discard);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void offspringIsTakenInAgain(GameTestHelper helper) {
        FakePlayer player = parent(helper, 1);
        helper.assertTrue(tear(player), "could not tear one off");
        OffspringEntity child = only(helper, player);
        child.setNoAi(true);
        child.moveTo(helper.absolutePos(new BlockPos(4, 2, 6)).getBottomCenter());
        child.setHealth(child.getMaxHealth() / 2);
        double before = Devourer.get(player).hunger();
        player.lookAt(EntityAnchorArgument.Anchor.EYES, child.getBoundingBox().getCenter());
        helper.assertTrue(Offspring.use(player) && child.isRemoved(), "was not taken in");
        near(helper, Devourer.get(player).hunger(), before + SkillConfig.OFFSPRING_COST.get() * SkillConfig.OFFSPRING_RETURN.get() / 2, "returned");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void offspringIsNoPreyAndNoTarget(GameTestHelper helper) {
        FakePlayer player = parent(helper, 1);
        helper.assertTrue(tear(player), "could not tear one off");
        OffspringEntity child = only(helper, player);
        helper.assertTrue(!Devourer.isEdible(child) && !Tentacle.canAbsorb(player, child), "the owner would eat it as prey");
        float health = child.getHealth();
        child.hurt(helper.getLevel().damageSources().playerAttack(player), 5);
        near(helper, child.getHealth(), health, "hurt by the owner");
        helper.assertTrue(!child.canAttack(player), "attacks its owner");

        CompoundTag tag = new CompoundTag();
        child.saveWithoutId(tag);
        OffspringEntity copy = com.Harbinger.sporeaddon.AddonEntities.OFFSPRING.get().create(helper.getLevel());
        copy.load(tag);
        helper.assertTrue(copy.isOwnedBy(player) && copy.timeLeft() == child.timeLeft() && copy.getMaxHealth() == child.getMaxHealth(), "not saved");
        child.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void offspringFightsAndFallsApart(GameTestHelper helper) {
        FakePlayer player = parent(helper, 3);
        helper.assertTrue(tear(player), "could not tear one off");
        OffspringEntity child = only(helper, player);
        Mob enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 2, 6));
        helper.succeedWhen(() -> {
            helper.assertTrue(enemy.getHealth() < enemy.getMaxHealth(), "does not fight");
            // Without its owner it does not go on
            player.discard();
            helper.assertTrue(child.isRemoved(), "still alive without an owner");
            enemy.discard();
        });
    }
}
