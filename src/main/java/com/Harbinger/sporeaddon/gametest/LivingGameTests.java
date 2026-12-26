package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.living.LivingContent;
import com.Harbinger.sporeaddon.industry.living.SpineShaftBlock;
import com.Harbinger.sporeaddon.industry.living.TendonBlock;
import com.Harbinger.sporeaddon.industry.living.TendonBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class LivingGameTests {
    private static final String EMPTY = "gametest_empty";

    private static BlockState spine(Direction.Axis axis) { return LivingContent.SPINE_SHAFT.get().defaultBlockState().setValue(SpineShaftBlock.AXIS, axis); }

    private static BlockState tendon(Direction facing) { return LivingContent.TENDON.get().defaultBlockState().setValue(TendonBlock.FACING, facing); }

    private static void tick(GameTestHelper helper, BlockPos pos, int times) {
        for (int i = 0; i < times; i++) helper.getBlockState(pos).randomTick(helper.getLevel(), helper.absolutePos(pos), helper.getLevel().random);
    }

    /** The test helper's own useBlock leaves out what a block does with the item in hand. */
    private static void use(GameTestHelper helper, BlockPos pos, Player player) {
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter(), Direction.NORTH, at, false));
    }

    private static Recipe<?> recipe(GameTestHelper helper, String id) {
        var found = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, id));
        helper.assertTrue(found.isPresent(), "recipe " + id + " did not load");
        return found.get().value();
    }

    @GameTest(template = EMPTY)
    public static void livingRecipesLoad(GameTestHelper helper) {
        for (String id : List.of("milling/biomass", "crushing/biomass", "crushing/biomass_block", "compacting/bile", "mixing/fungal_bonemeal", "mixing/organic_steel")) {
            ProcessingRecipe<?, ?> recipe = (ProcessingRecipe<?, ?>) recipe(helper, id);
            helper.assertTrue(recipe.getIngredients().stream().noneMatch(i -> i.hasNoItems()), id + " has an empty ingredient");
            helper.assertTrue(recipe.getRollableResults().stream().noneMatch(r -> r.getStack().isEmpty()), id + " has an empty result");
        }
        helper.assertTrue(((ProcessingRecipe<?, ?>) recipe(helper, "compacting/bile")).getFluidResults().getFirst().getAmount() == 250, "compacting gives no bile");
        helper.assertTrue(((ProcessingRecipe<?, ?>) recipe(helper, "mixing/organic_steel")).getFluidIngredients().size() == 1, "organic steel needs no bile");
        recipe(helper, "spine_shaft");
        recipe(helper, "tendon");
        for (String branch : List.of("predator", "carapace", "mobility", "perception")) {
            SequencedAssemblyRecipe recipe = (SequencedAssemblyRecipe) recipe(helper, "sequenced_assembly/" + branch + "_dna");
            helper.assertTrue(recipe.getSequence().size() == 4 && recipe.getLoops() == 5, branch + " has the wrong steps");
            Item dna = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, branch + "_dna"));
            helper.assertTrue(recipe.resultPool.getFirst().getStack().is(dna) && recipe.getOutputChance() == 0.8F, branch + " chance is " + recipe.getOutputChance());
            helper.assertTrue(!recipe.getIngredient().hasNoItems(), branch + " has no base item");
            recipe.getSequence().forEach(step -> helper.assertTrue(
                    step.getRecipe().getIngredients().stream().noneMatch(i -> i.hasNoItems()), branch + " has a step without items"));
        }
        helper.succeed();
    }

    /** The first step alone tells the four branches apart, as they start from the same item. */
    @GameTest(template = EMPTY)
    public static void lootDecidesTheBranch(GameTestHelper helper) {
        var loot = java.util.Map.of("predator", Items.BONE, "carapace", Items.LEATHER, "mobility", Items.FEATHER, "perception", Items.SPIDER_EYE);
        loot.forEach((branch, item) -> loot.keySet().forEach(other -> {
            SequencedAssemblyRecipe recipe = (SequencedAssemblyRecipe) recipe(helper, "sequenced_assembly/" + other + "_dna");
            boolean fits = recipe.getSequence().getFirst().getRecipe().getIngredients().get(1).test(new ItemStack(item));
            helper.assertTrue(fits == branch.equals(other), item + " and " + other);
        }));
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void spineShaftTurnsAndHeals(GameTestHelper helper) {
        Block motor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor"));
        Block shaft = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "shaft"));
        helper.setBlock(1, 2, 4, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        for (int x = 2; x <= 5; x++) helper.setBlock(x, 2, 4, spine(Direction.Axis.X));
        helper.setBlock(6, 2, 4, shaft.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        BlockPos end = new BlockPos(6, 2, 4), middle = new BlockPos(4, 2, 4);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(speed(helper, end) != 0, "a spine shaft does not carry rotation to a shaft"))
                .thenExecute(() -> helper.setBlock(middle, Blocks.AIR))
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(speed(helper, end) == 0, "turns through a gap");
                    tick(helper, new BlockPos(3, 2, 4), 1);
                    helper.assertBlockState(middle, state -> state.equals(spine(Direction.Axis.X)), () -> "the gap stayed open");
                })
                .thenIdle(20)
                .thenExecute(() -> helper.assertTrue(speed(helper, end) != 0, "the healed piece does not turn"))
                .thenSucceed();
    }

    private static float speed(GameTestHelper helper, BlockPos pos) { return ((KineticBlockEntity) helper.getBlockEntity(pos)).getSpeed(); }

    @GameTest(template = EMPTY)
    public static void spineShaftGrowsOnlyIntoFreeSpace(GameTestHelper helper) {
        BlockPos start = new BlockPos(4, 2, 4);
        helper.setBlock(start, spine(Direction.Axis.X));
        helper.setBlock(6, 2, 4, Blocks.TORCH);
        helper.setBlock(3, 2, 4, Blocks.WATER);
        for (int i = 0; i < 40; i++) for (int x = 4; x < 6; x++) if (helper.getBlockState(new BlockPos(x, 2, 4)).is(LivingContent.SPINE_SHAFT.get())) tick(helper, new BlockPos(x, 2, 4), 3);
        helper.assertBlockPresent(LivingContent.SPINE_SHAFT.get(), new BlockPos(5, 2, 4));
        helper.assertBlockPresent(Blocks.TORCH, new BlockPos(6, 2, 4));
        helper.assertBlockPresent(Blocks.WATER, new BlockPos(3, 2, 4));
        helper.setBlock(3, 2, 4, Blocks.AIR);

        BlockPos sealed = new BlockPos(4, 5, 4);
        helper.setBlock(sealed, spine(Direction.Axis.Y));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        use(helper, sealed, player);
        tick(helper, sealed, 100);
        helper.assertBlockPresent(Blocks.AIR, sealed.above());
        helper.assertBlockPresent(Blocks.AIR, sealed.below());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL, 2));
        use(helper, sealed, player);
        helper.assertTrue(helper.getBlockState(sealed.above()).is(LivingContent.SPINE_SHAFT.get()) != helper.getBlockState(sealed.below()).is(LivingContent.SPINE_SHAFT.get()),
                "bone meal did not make it grow by one");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "bone meal was not used up");
        helper.succeed();
    }

    private static int count(GameTestHelper helper, BlockPos chest) {
        return ((BaseContainerBlockEntity) helper.getBlockEntity(chest)).countItem(Items.IRON_INGOT);
    }

    private static int onTheWay(GameTestHelper helper) {
        int[] sum = {0};
        helper.forEveryBlockInStructure(pos -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TendonBlockEntity tendon) sum[0] += tendon.carried().getCount();
        });
        return sum[0] + lying(helper);
    }

    /** Dropped items fall to the ground under the structure, where the test helper does not look. */
    private static int lying(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1, 4, 1), item -> item.getItem().is(Items.IRON_INGOT))
                .stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void tendonsLoseNothing(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 2, 4), to = new BlockPos(4, 2, 6);
        helper.setBlock(from, Blocks.CHEST);
        helper.setBlock(to, Blocks.CHEST);
        ((BaseContainerBlockEntity) helper.getBlockEntity(from)).setItem(3, new ItemStack(Items.IRON_INGOT, 61));
        // Around a corner, and past a chest that belongs to somebody else
        helper.setBlock(2, 2, 4, tendon(Direction.EAST));
        helper.setBlock(3, 2, 4, tendon(Direction.EAST));
        helper.setBlock(4, 2, 4, tendon(Direction.SOUTH));
        helper.setBlock(4, 2, 5, tendon(Direction.SOUTH));
        BlockPos stranger = new BlockPos(4, 2, 3);
        helper.setBlock(stranger, Blocks.CHEST);
        ((BaseContainerBlockEntity) helper.getBlockEntity(stranger)).setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
        helper.onEachTick(() -> {
            int total = count(helper, from) + count(helper, to) + onTheWay(helper);
            helper.assertTrue(total == 61, "there are " + total + " ingots instead of 61: " + count(helper, from) + " left, " + count(helper, to) + " arrived, " + onTheWay(helper) + " between, at tick " + helper.getTick());
        });
        helper.runAfterDelay(80, () -> helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(3, 2, 4)), true));
        helper.runAfterDelay(90, () -> {
            tick(helper, new BlockPos(2, 2, 4), 1);
            helper.assertBlockState(new BlockPos(3, 2, 4), state -> state.equals(tendon(Direction.EAST)), () -> "the gap was not closed the right way");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(count(helper, from) == 0 && count(helper, to) + lying(helper) == 61 && count(helper, to) > 40, "not everything arrived");
            helper.assertTrue(((BaseContainerBlockEntity) helper.getBlockEntity(stranger)).countItem(Items.GOLD_INGOT) == 5, "took from a chest beside the row");
            helper.killAllEntities();
        });
    }

    @GameTest(template = EMPTY)
    public static void tendonGrowsToAChest(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 2, 2), wall = new BlockPos(3, 2, 2), to = new BlockPos(5, 2, 5);
        helper.setBlock(from, Blocks.CHEST);
        helper.setBlock(to, Blocks.BARREL);
        helper.setBlock(2, 2, 2, tendon(Direction.EAST));
        helper.setBlock(wall, Blocks.GLASS);
        for (int i = 0; i < 50; i++) tick(helper, new BlockPos(2, 2, 2), 1);
        helper.assertBlockPresent(Blocks.GLASS, wall);
        helper.setBlock(wall, Blocks.AIR);
        for (int i = 0; i < 100; i++) {
            helper.forEveryBlockInStructure(pos -> {
                if (helper.getBlockState(pos).is(LivingContent.TENDON.get())) tick(helper, pos.immutable(), 1);
            });
        }
        BlockPos pos = new BlockPos(2, 2, 2);
        int length = 0;
        while (helper.getBlockState(pos).is(LivingContent.TENDON.get()) && length++ < 20) pos = pos.relative(helper.getBlockState(pos).getValue(TendonBlock.FACING));
        helper.assertTrue(pos.equals(to), "the row ends at " + pos + " after " + length);
        helper.assertTrue(length == 6, "the way is " + length + " long");
        helper.succeed();
    }
}
