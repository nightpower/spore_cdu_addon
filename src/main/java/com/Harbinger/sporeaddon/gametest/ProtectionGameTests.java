package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.protection.Protection;
import com.Harbinger.sporeaddon.protection.Protective;
import com.Harbinger.sporeaddon.protection.ProtectiveShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class ProtectionGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    private static boolean infect(GameTestHelper helper, BlockPos pos, Block block) {
        return helper.getLevel().setBlock(helper.absolutePos(pos), block.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static Mob spawn(GameTestHelper helper, String name, BlockPos pos, MobSpawnType reason) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", name));
        return (Mob) type.spawn(helper.getLevel(), helper.absolutePos(pos), reason);
    }

    @GameTest(template = EMPTY)
    public static void whatStandsOnTheBlockIsNotInfected(GameTestHelper helper) {
        helper.setBlock(CENTER, AddonBlocks.STERILE_BLOCK.get());
        helper.setBlock(CENTER.above(), Blocks.OAK_PLANKS);
        helper.setBlock(CENTER.above(2), Blocks.CHEST);

        helper.assertTrue(!infect(helper, CENTER, Sblocks.INFESTED_STONE.get()), "the block itself was infected");
        helper.assertTrue(!infect(helper, CENTER.above(), Sblocks.ROTTEN_PLANKS.get()), "planks on the block were infected");
        helper.assertTrue(!infect(helper, CENTER.above(2), Sblocks.BIOMASS_BLOCK.get()), "a chest on planks on the block was infected");
        helper.assertTrue(!infect(helper, CENTER.above(3), Sblocks.MYCELIUM_VEINS.get()), "veins grew on the chest");
        helper.assertTrue(!infect(helper, CENTER.north(), Sblocks.WALL_GROWTHS.get()), "a growth hangs on the side");
        helper.assertBlockPresent(Blocks.CHEST, CENTER.above(2));

        BlockPos planks = helper.absolutePos(CENTER.above());
        FallingBlockEntity.fall(helper.getLevel(), planks, Sblocks.ROTTEN_PLANKS.get().defaultBlockState());
        helper.assertBlockPresent(Blocks.OAK_PLANKS, CENTER.above());

        // Outside of the area and with ordinary blocks nothing changes
        helper.assertTrue(infect(helper, CENTER.north(2), Sblocks.INFESTED_DIRT.get()), "the infection stopped too far away");
        helper.assertTrue(infect(helper, CENTER.east(), Blocks.DIRT), "ordinary blocks cannot be placed");
        helper.assertTrue(infect(helper, CENTER.west(), Sblocks.CDU.get()), "machines of Spore cannot be placed");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void betterBlocksReachFarther(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(CENTER);
        Block[] blocks = {AddonBlocks.STERILE_BLOCK.get(), AddonBlocks.REINFORCED_STERILE_BLOCK.get(), AddonBlocks.PURIFYING_BLOCK.get()};
        int[] side = {1, 2, 4}, up = {3, 6, 12};
        for (int i = 0; i < blocks.length; i++) {
            helper.setBlock(CENTER, blocks[i]);
            helper.assertTrue(Protection.covers(helper.getLevel(), pos.offset(side[i], up[i], -side[i])), "corner is open, block " + i);
            helper.assertTrue(!Protection.covers(helper.getLevel(), pos.offset(side[i] + 1, 0, 0)), "reaches too far, block " + i);
            helper.assertTrue(!Protection.covers(helper.getLevel(), pos.above(up[i] + 1)), "reaches too high, block " + i);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sporeMobsDoNotAppear(GameTestHelper helper) {
        helper.setBlock(CENTER, AddonBlocks.STERILE_BLOCK.get());
        spawn(helper, "inf_human", CENTER.above(), MobSpawnType.NATURAL);
        helper.assertEntityNotPresent(EntityType.byString("spore:inf_human").orElseThrow());
        // One that a player places with an egg is wanted there
        Mob egg = spawn(helper, "inf_human", CENTER.above(), MobSpawnType.SPAWN_EGG);
        helper.assertTrue(egg != null && egg.isAddedToLevel(), "a spawn egg did not work");
        egg.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void onlyTheSimpleBlockBreaks(GameTestHelper helper) {
        BlockPos simple = new BlockPos(2, 1, 4), strong = new BlockPos(6, 1, 4);
        helper.setBlock(simple, AddonBlocks.STERILE_BLOCK.get());
        helper.setBlock(strong, AddonBlocks.REINFORCED_STERILE_BLOCK.get());
        for (BlockPos pos : new BlockPos[]{simple, strong}) {
            var at = helper.absolutePos(pos).above().getCenter();
            helper.getLevel().explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.TNT);
        }
        helper.assertBlockNotPresent(AddonBlocks.STERILE_BLOCK.get(), simple);
        helper.assertBlockPresent(AddonBlocks.REINFORCED_STERILE_BLOCK.get(), strong);

        BlockPos pos = helper.absolutePos(strong);
        var state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(state.getDestroySpeed(helper.getLevel(), pos) < 0, "mobs can break it");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(state.getDestroyProgress(player, helper.getLevel(), pos) == 0, "breaks by hand");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(state.getDestroyProgress(player, helper.getLevel(), pos) == 0, "breaks with an iron pickaxe");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        helper.assertTrue(state.getDestroyProgress(player, helper.getLevel(), pos) > 0, "the owner cannot take it back");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void purifyingBlockKillsOnlySpore(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, AddonBlocks.PURIFYING_BLOCK.get());
        Mob infected = spawn(helper, "inf_human", new BlockPos(3, 2, 3), MobSpawnType.SPAWN_EGG);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 6));
        infected.setHealth(infected.getMaxHealth());
        helper.runAfterDelay(50, () -> helper.assertTrue(infected.getHealth() < infected.getMaxHealth(), "is not hurt"));
        helper.succeedWhen(() -> {
            helper.assertTrue(!infected.isAlive(), "still alive with " + infected.getHealth());
            helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "a pig was hurt");
        });
    }

    @GameTest(template = EMPTY)
    public static void everyShapeProtectsLikeItsBlock(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(CENTER);
        int[] side = {1, 2, 4};
        for (Protective.Tier tier : Protective.Tier.values()) {
            for (var shape : ProtectiveShapes.of(tier).blocks()) {
                Block block = shape.get();
                helper.setBlock(CENTER.below(), Blocks.STONE);
                helper.setBlock(CENTER, block);
                int reach = side[tier.ordinal()];
                helper.assertTrue(Protection.covers(helper.getLevel(), pos.east(reach)) && !Protection.covers(helper.getLevel(), pos.east(reach + 1)),
                        block + " covers the wrong area");
                helper.assertTrue(!infect(helper, CENTER, Sblocks.INFESTED_STONE.get()), block + " was infected");
                helper.assertTrue(block.asItem() != Items.AIR, block + " has no item");
                float hardness = helper.getBlockState(CENTER).getDestroySpeed(helper.getLevel(), pos);
                helper.assertTrue(hardness < 0 == tier.unbreakable(), block + " has the wrong hardness " + hardness);
                var at = pos.above(2).getCenter();
                helper.getLevel().explode(null, at.x, at.y - 1, at.z, 5, Level.ExplosionInteraction.TNT);
                helper.assertTrue(helper.getBlockState(CENTER).is(block) == tier.unbreakable(), block + " and the explosion");
                helper.setBlock(CENTER, Blocks.AIR);
                helper.killAllEntities();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void doorsOpenForPlayersOnly(GameTestHelper helper) {
        for (Protective.Tier tier : Protective.Tier.values()) {
            Block door = ProtectiveShapes.of(tier).door().get();
            helper.setBlock(CENTER.below(), Blocks.STONE);
            helper.setBlock(CENTER, door.defaultBlockState());
            helper.setBlock(CENTER.above(), door.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            // Mobs open and break only what this calls a wooden door
            helper.assertTrue(!DoorBlock.isWoodenDoor(helper.getBlockState(CENTER)), "mobs can open " + door);
            helper.useBlock(CENTER, helper.makeMockPlayer(GameType.SURVIVAL));
            helper.assertBlockProperty(CENTER, DoorBlock.OPEN, true);
            helper.assertBlockProperty(CENTER.above(), DoorBlock.OPEN, true);
            helper.useBlock(CENTER.above(), helper.makeMockPlayer(GameType.SURVIVAL));
            helper.assertBlockProperty(CENTER, DoorBlock.OPEN, false);
            // Digging the ground away does not get rid of an unbreakable door
            helper.setBlock(CENTER.below(), Blocks.AIR);
            helper.assertTrue(helper.getBlockState(CENTER).is(door) == tier.unbreakable() && helper.getBlockState(CENTER.above()).is(door) == tier.unbreakable(),
                    door + " without ground");
            helper.setBlock(CENTER, Blocks.AIR);
            helper.setBlock(CENTER.above(), Blocks.AIR);
        }
        helper.succeed();
    }

    /** The loot tables, asked the way the game does it. */
    @GameTest(template = EMPTY)
    public static void shapesDropThemselves(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(CENTER);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        for (ProtectiveShapes shapes : ProtectiveShapes.all()) {
            for (var shape : shapes.blocks()) {
                var state = shape.get().defaultBlockState();
                int count = 1;
                if (state.hasProperty(SlabBlock.TYPE)) {
                    state = state.setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                    count = 2;
                }
                helper.assertTrue(pickaxe.isCorrectToolForDrops(state), "a diamond pickaxe does not take " + shape.get());
                var drops = Block.getDrops(state, helper.getLevel(), pos, null, null, pickaxe);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(shape.get().asItem()) && drops.get(0).getCount() == count, shape.get() + " drops " + drops);
                if (state.hasProperty(DoorBlock.HALF)) {
                    drops = Block.getDrops(state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), helper.getLevel(), pos, null, null, pickaxe);
                    helper.assertTrue(drops.isEmpty(), "a door drops twice");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void purifyingSlabBurns(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, ProtectiveShapes.of(Protective.Tier.PURIFYING).slab().get());
        Mob infected = spawn(helper, "inf_human", new BlockPos(4, 2, 4), MobSpawnType.SPAWN_EGG);
        infected.setHealth(infected.getMaxHealth());
        helper.succeedWhen(() -> helper.assertTrue(infected.getHealth() < infected.getMaxHealth(), "is not hurt"));
    }

    /** Spore's own spreading code, run until an unprotected copy of the same room is thoroughly infected. */
    @GameTest(template = EMPTY)
    public static void realSpreadLeavesTheRoomAlone(GameTestHelper helper) {
        var spread = new com.Harbinger.Spore.Sentities.FoliageSpread() {};
        helper.assertTrue(spreadThrough(helper, spread, Blocks.STONE_BRICKS) > 10, "the spread does nothing, so the test proves nothing");
        helper.assertTrue(spreadThrough(helper, spread, AddonBlocks.STERILE_BLOCK.get()) == 0, "something in the protected room is infected");
        helper.succeed();
    }

    private static int spreadThrough(GameTestHelper helper, com.Harbinger.Spore.Sentities.FoliageSpread spread, Block floor) {
        for (int x = 1; x < 8; x++) for (int z = 1; z < 8; z++) for (int y = 1; y < 4; y++) {
            Block block = y == 1 ? floor : x == 1 || x == 7 ? Blocks.OAK_LOG : z == 1 ? Blocks.STONE : z == 7 ? Blocks.OAK_PLANKS : Blocks.AIR;
            helper.setBlock(x, y, z, block);
        }
        helper.setBlock(4, 2, 4, Blocks.CHEST);
        for (int round = 0; round < 150; round++) {
            for (int x = 1; x < 8; x++) for (int z = 1; z < 8; z++) for (int y = 1; y < 4; y++) {
                BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
                spread.SpreadFoliageAndConvert(helper.getLevel(), helper.getLevel().getBlockState(pos), pos);
            }
        }
        int infected = 0;
        for (int x = 1; x < 8; x++) for (int z = 1; z < 8; z++) for (int y = 1; y < 4; y++) {
            if (Protection.isInfection(helper.getBlockState(new BlockPos(x, y, z)))) infected++;
        }
        return infected;
    }
}
