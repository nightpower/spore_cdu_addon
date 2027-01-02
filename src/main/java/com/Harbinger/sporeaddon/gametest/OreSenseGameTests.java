package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The hand that feels for ore. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class OreSenseGameTests {
    private static final String EMPTY = "gametest_empty";

    private static FakePlayer player(GameTestHelper helper) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "miner"));
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 2)).getBottomCenter());
        Symbiosis.set(player, new SymbiosisData(true, 0, 0, Map.of(), Map.of()).withMutation(Mutation.ORE_SENSE.id, 1)
                .withMutation(Mutation.CLEAVER_ARM.id, 1));
        return player;
    }

    private static Block infected() { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("spore:infested_stone")); }

    private static boolean has(GameTestHelper helper, List<BlockPos> found, BlockPos pos) { return found.contains(helper.absolutePos(pos)); }

    @GameTest(template = EMPTY)
    public static void oreSenseReachesFiveTenTwenty(GameTestHelper helper) {
        helper.assertTrue(OreSense.range(1) == 5 && OreSense.range(2) == 10 && OreSense.range(3) == 20, "wrong depth");
        helper.assertTrue(Mutation.ORE_SENSE.maxLevel == 3, "wrong number of levels");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void oreIsFeltOnlyStraightBehindTheWall(GameTestHelper helper) {
        BlockPos wall = new BlockPos(4, 3, 2);
        BlockPos near = wall.south(4), far = wall.south(5), aside = wall.south(2).east(3), before = wall.north();
        for (BlockPos pos : List.of(near, far, aside, before)) helper.setBlock(pos, Blocks.DEEPSLATE_DIAMOND_ORE);
        List<BlockPos> found = new ArrayList<>();
        for (OreSense.Found ore : OreSense.ahead(helper.getLevel(), helper.absolutePos(wall), helper.getTestRotation().rotate(Direction.NORTH), 5, 2)) {
            found.add(ore.pos());
            helper.assertTrue(ore.depth() == 4, "wrong depth " + ore.depth());
        }
        helper.assertTrue(found.size() == 1 && has(helper, found, near), "found the wrong ones: " + found.size());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void theImpulseFollowsTheInfection(GameTestHelper helper) {
        for (int x = 1; x < 8; x++) helper.setBlock(x, 2, 1, infected());
        for (int z = 1; z < 8; z++) helper.setBlock(7, 2, z, infected());
        // Another patch without a link to the first one
        helper.setBlock(1, 2, 7, infected());
        BlockPos beside = new BlockPos(5, 2, 7), behind = new BlockPos(4, 2, 7), lonely = new BlockPos(1, 4, 7), loose = new BlockPos(3, 6, 5);
        for (BlockPos pos : List.of(beside, behind, lonely, loose)) helper.setBlock(pos, Blocks.IRON_ORE);
        OreSense.Wave wave = new OreSense.Wave(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), 32, 2);
        List<BlockPos> found = new ArrayList<>();
        int steps = 0;
        while (!wave.isOver() && steps++ < 100) found.addAll(wave.step());
        helper.assertTrue(steps > 8 && steps < 20, "ran " + steps + " steps");
        helper.assertTrue(has(helper, found, beside) && has(helper, found, behind), "missed the vein");
        helper.assertTrue(!has(helper, found, lonely) && !has(helper, found, loose), "felt ore without infection next to it");
        helper.assertTrue(found.size() == 2, "some ore twice: " + found.size());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void theOreHandNeedsToBeOutAndFree(GameTestHelper helper) {
        FakePlayer player = player(helper);
        BlockPos wall = new BlockPos(4, 3, 4);
        helper.setBlock(wall, Blocks.STONE);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absolutePos(wall).getCenter());
        helper.assertTrue(!OreSense.touch(player), "works without the hand");
        Mutations.toggleCleaver(player);
        OreSense.toggle(player);
        helper.assertTrue(OreSense.isOut(player) && !Mutations.isCleaverOut(player), "two arms in one place");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(!OreSense.touch(player), "works with an item in the hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(OreSense.touch(player), "does not work");
        helper.assertTrue(!OreSense.touch(player), "no cooldown");
        Mutations.toggleCleaver(player);
        helper.assertTrue(!OreSense.isOut(player) && Mutations.isCleaverOut(player), "the cleaver does not take its place");
        helper.succeed();
    }
}
