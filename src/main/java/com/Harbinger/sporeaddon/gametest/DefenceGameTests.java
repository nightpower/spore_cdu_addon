package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.Spore.core.Sfluids;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.CleanAir;
import com.Harbinger.sporeaddon.industry.defence.DefenceContent;
import com.Harbinger.sporeaddon.industry.defence.SeismicSensorBlock;
import com.Harbinger.sporeaddon.industry.defence.ShipSpace;
import com.Harbinger.sporeaddon.industry.defence.SporeFilterBlock;
import com.Harbinger.sporeaddon.industry.defence.SporeFilterBlockEntity;
import com.Harbinger.sporeaddon.industry.defence.SprayerBlock;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class DefenceGameTests {
    private static final String EMPTY = "gametest_empty";

    private static Block create(String name) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name)); }

    /** A stone room of 3x3x3 with a filter in the northern wall, turned by a motor outside. */
    private static void room(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 3, 6, 5, 7)) {
            boolean inside = pos.getX() > 2 && pos.getX() < 6 && pos.getY() > 1 && pos.getY() < 5 && pos.getZ() > 3 && pos.getZ() < 7;
            helper.setBlock(pos, inside ? Blocks.AIR : Blocks.STONE);
        }
        helper.setBlock(FILTER, DefenceContent.SPORE_FILTER.get().defaultBlockState().setValue(SporeFilterBlock.FACING, Direction.SOUTH));
        helper.setBlock(FILTER.north(), create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
    }

    private static final BlockPos FILTER = new BlockPos(4, 3, 3), INSIDE = new BlockPos(3, 2, 6), OUTSIDE = new BlockPos(4, 2, 8);

    private static boolean clean(GameTestHelper helper, BlockPos pos) { return CleanAir.covers(helper.getLevel(), helper.absolutePos(pos)); }

    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void filterCleansClosedRoomWhileTurning(GameTestHelper helper) {
        room(helper);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, INSIDE);
        pig.addEffect(new MobEffectInstance(Seffects.MYCELIUM, 6000));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(clean(helper, INSIDE), "the room is not clean"))
                .thenWaitUntil(() -> helper.assertFalse(pig.hasEffect(Seffects.MYCELIUM), "the pig is still infected"))
                .thenExecute(() -> {
                    helper.assertTrue(helper.getBlockState(FILTER).getValue(SporeFilterBlock.LIT), "the lamp is off");
                    helper.assertTrue(clean(helper, INSIDE.below()), "a machine in the floor of the room is not covered");
                    helper.assertFalse(clean(helper, OUTSIDE), "the air outside is clean");
                    helper.setBlock(FILTER.north(), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertFalse(clean(helper, INSIDE), "still clean without rotation"))
                .thenWaitUntil(() -> helper.assertFalse(helper.getBlockState(FILTER).getValue(SporeFilterBlock.LIT), "the lamp is on"))
                .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void filterCleansOnlyNearbyInOpenRoom(GameTestHelper helper) {
        room(helper);
        helper.setBlock(4, 5, 5, Blocks.AIR);
        BlockPos front = FILTER.south();
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(clean(helper, front.offset(0, 0, 2)), "not clean nearby");
            helper.assertFalse(clean(helper, front.offset(3, 0, 3)), "clean beyond the radius");
            // A pane closes the hole again
            helper.setBlock(4, 5, 5, Blocks.GLASS_PANE);
        });
        helper.startSequence().thenIdle(110)
                .thenWaitUntil(() -> helper.assertTrue(clean(helper, new BlockPos(6, 4, 6)) && !clean(helper, OUTSIDE), "the pane does not close the room"))
                .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void overstressedFilterDoesNotWork(GameTestHelper helper) {
        room(helper);
        // A hand crank gives 256 su, the press on the same shaft alone takes all of it
        helper.setBlock(FILTER.north(), create("mechanical_press").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        BlockPos crank = FILTER.north(2);
        helper.setBlock(crank, create("hand_crank").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        helper.runAfterDelay(2, () -> ((HandCrankBlockEntity) helper.getBlockEntity(crank)).turn(false));
        helper.runAfterDelay(7, () -> {
            SporeFilterBlockEntity filter = (SporeFilterBlockEntity) helper.getBlockEntity(FILTER);
            helper.assertTrue(filter.getTheoreticalSpeed() != 0, "the crank does not turn the filter");
            helper.assertTrue(filter.isOverStressed(), "the filter takes no stress");
            helper.assertFalse(filter.isWorking(), "works although overstressed");
            helper.succeed();
        });
    }

    private static final BlockPos SPRAYER = new BlockPos(4, 2, 1);

    private static IFluidHandler sprayer(GameTestHelper helper, Fluid fluid) {
        helper.setBlock(SPRAYER, DefenceContent.SPRAYER.get().defaultBlockState().setValue(SprayerBlock.FACING, Direction.SOUTH));
        BlockPos pos = helper.absolutePos(SPRAYER);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.SOUTH) == null, "a pipe fits on the nozzle");
        IFluidHandler tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.NORTH);
        helper.assertTrue(tank != null, "no pipe fits on the back");
        helper.assertTrue(tank.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE) == 0, "takes lava");
        helper.assertTrue(tank.fill(new FluidStack(fluid, 4000), IFluidHandler.FluidAction.EXECUTE) == 4000, "does not take the fluid");
        return tank;
    }

    private static final BlockState INFECTED = Sblocks.BIOMASS_BLOCK.get().defaultBlockState();

    @GameTest(template = EMPTY, timeoutTicks = 300)
    public static void sprayedAntisepticCleansUpToWalls(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, INFECTED);
        for (int x = 0; x < 9; x++) for (int y = 2; y < 6; y++) helper.setBlock(x, y, 6, Blocks.STONE);
        helper.setBlock(4, 2, 7, INFECTED);
        IFluidHandler tank = sprayer(helper, DefenceContent.ANTISEPTIC.get());
        helper.setBlock(SPRAYER.north(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(tank.getFluidInTank(0).getAmount() == 4000, "sprays with a redstone signal");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 1, 4)) == INFECTED, "cleaned with a redstone signal");
            helper.setBlock(SPRAYER.north(), Blocks.AIR);
        });
        helper.startSequence().thenIdle(60).thenWaitUntil(() -> {
            for (int z = 3; z < 6; z++) helper.assertFalse(helper.getBlockState(new BlockPos(4, 1, z)) == INFECTED, "not clean at " + z);
        }).thenExecute(() -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 7)) == INFECTED, "cleans through the wall");
            helper.assertTrue(helper.getBlockState(new BlockPos(0, 1, 2)) == INFECTED, "cleans beside itself");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, 6));
            helper.assertTrue(tank.getFluidInTank(0).getAmount() < 4000, "uses nothing");
        }).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void sprayedBileHurtsMobsInFront(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        Fluid bile = BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.getFluidType() == Sfluids.BILE_FLUID_TYPE
                && fluid.isSource(fluid.defaultFluidState())).findFirst().orElseThrow();
        LivingEntity front = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 5)), beside = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 1));
        LivingEntity infected = (LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "inf_human"))
                .spawn(helper.getLevel(), helper.absolutePos(new BlockPos(5, 2, 6)), MobSpawnType.SPAWN_EGG);
        ((net.minecraft.world.entity.Mob) infected).setNoAi(true);
        sprayer(helper, bile);
        helper.succeedWhen(() -> {
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "the cow in front is whole");
            helper.assertTrue(infected.getHealth() < infected.getMaxHealth(), "the infected is whole");
            helper.assertTrue(beside.getHealth() == beside.getMaxHealth(), "the cow beside is hurt");
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "seismic")
    public static void sensorFeelsDiggingWorm(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.DIRT);
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, DefenceContent.SEISMIC_SENSOR.get());
        FleshWorm worm = AddonEntities.FLESH_WORM.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(6, 2, 6)), MobSpawnType.SPAWN_EGG);
        helper.startSequence().thenIdle(25)
                .thenExecute(() -> helper.assertTrue(helper.getBlockState(pos).getValue(SeismicSensorBlock.POWER) == 0, "a signal without digging"))
                .thenWaitUntil(() -> helper.assertTrue(worm.isBurrowing() || worm.digIn(), "the worm does not dig"))
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(pos).getValue(SeismicSensorBlock.POWER) >= 10, "no strong signal"))
                .thenExecute(worm::discard)
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(pos).getValue(SeismicSensorBlock.POWER) == 0, "the signal stays"))
                .thenExecute(helper::killAllEntities).thenSucceed();
    }

    /** What a train does with the sprayer on it, without the train. */
    @GameTest(template = EMPTY)
    public static void sprayerCleansFromMovingContraption(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, INFECTED);
        BlockPos tank = new BlockPos(0, 6, 0);
        helper.setBlock(tank, create("fluid_tank"));
        IFluidHandler fluid = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(tank), null);
        helper.assertTrue(fluid.fill(new FluidStack(DefenceContent.ANTISEPTIC.get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "the tank takes no antiseptic");

        BearingContraption contraption = new BearingContraption(false, Direction.UP);
        contraption.getStorage().addBlock(helper.getLevel(), helper.getBlockState(tank), helper.absolutePos(tank), BlockPos.ZERO, helper.getBlockEntity(tank));
        contraption.getStorage().initialize();
        BlockState state = DefenceContent.SPRAYER.get().defaultBlockState().setValue(SprayerBlock.FACING, Direction.DOWN);
        MovementBehaviour behaviour = MovementBehaviour.REGISTRY.get(state);
        helper.assertTrue(behaviour != null, "the sprayer does nothing on contraptions");
        MovementContext context = new MovementContext(helper.getLevel(), new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, state, new CompoundTag()), contraption);
        context.rotation = vector -> vector;
        BlockPos under = helper.absolutePos(new BlockPos(4, 3, 4));
        context.position = Vec3.atCenterOf(under);
        behaviour.visitNewPosition(context, under);

        helper.assertTrue(contraption.getStorage().getFluids().getFluidInTank(0).getAmount() < 1000, "no fluid used");
        for (BlockPos pos : BlockPos.betweenClosed(4, 1, 4, 5, 1, 5)) helper.assertFalse(helper.getBlockState(pos) == INFECTED, "still infected at " + pos);
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 1, 0)) == INFECTED, "cleans too far");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void defenceRecipesLoadAndShipsAreUnderstood(GameTestHelper helper) {
        for (String name : new String[]{"spore_filter", "sprayer", "seismic_sensor", "mixing/antiseptic"}) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, name)).isPresent(), "no recipe " + name);
        }
        Vec3 here = Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO));
        helper.assertTrue(ShipSpace.available(), "Sable is not recognised");
        helper.assertTrue(ShipSpace.toWorld(helper.getLevel(), here).equals(here), "a place that is not on a ship moved");
        helper.succeed();
    }

    /** Makes a ship of Sable out of all blocks between the two corners. */
    static Object assemble(GameTestHelper helper, BlockPos from, BlockPos to) throws ReflectiveOperationException {
        BlockPos low = helper.absolutePos(from), high = helper.absolutePos(to);
        Class<?> box = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i"), boxView = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
        Object bounds = box.getConstructor(int.class, int.class, int.class, int.class, int.class, int.class)
                .newInstance(low.getX(), low.getY(), low.getZ(), high.getX(), high.getY(), high.getZ());
        java.util.List<BlockPos> blocks = new java.util.ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) blocks.add(pos.immutable());
        return Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper")
                .getMethod("assembleBlocks", net.minecraft.server.level.ServerLevel.class, BlockPos.class, Iterable.class, boxView)
                .invoke(null, helper.getLevel(), low, blocks, bounds);
    }

    /** A real flying ship of Sable: its blocks stand in a far-away plot and still clean the ground under the ship. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "ship")
    public static void sprayerCleansFromFlyingShip(GameTestHelper helper) throws ReflectiveOperationException {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, INFECTED);
        BlockPos nozzle = new BlockPos(4, 6, 4);
        helper.setBlock(nozzle.above(), Blocks.STONE);
        helper.setBlock(nozzle, DefenceContent.SPRAYER.get().defaultBlockState().setValue(SprayerBlock.FACING, Direction.DOWN));
        IFluidHandler tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(nozzle), Direction.UP);
        tank.fill(new FluidStack(DefenceContent.ANTISEPTIC.get(), 4000), IFluidHandler.FluidAction.EXECUTE);

        assemble(helper, nozzle, nozzle.above());
        helper.assertBlockPresent(Blocks.AIR, nozzle);
        // The ship falls and may tip over, so any of the ground will do
        helper.succeedWhen(() -> {
            int clean = 0;
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) if (helper.getBlockState(new BlockPos(x, 1, z)) != INFECTED) clean++;
            helper.assertTrue(clean > 0 && helper.getTick() > 100, "the ground under the ship is not clean");
        });
    }
}
