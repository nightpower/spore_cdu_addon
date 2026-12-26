package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Sfluids;
import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.reactor.BioreactorBlock;
import com.Harbinger.sporeaddon.industry.reactor.BioreactorBlockEntity;
import com.Harbinger.sporeaddon.industry.reactor.FleshEngineBlock;
import com.Harbinger.sporeaddon.industry.reactor.FleshEngineBlock.Mood;
import com.Harbinger.sporeaddon.industry.reactor.FleshEngineBlockEntity;
import com.Harbinger.sporeaddon.industry.reactor.ReactorConfig;
import com.Harbinger.sporeaddon.industry.reactor.ReactorContent;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class ReactorGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4), SHAFT = MACHINE.east();

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.DIRT);
    }

    /** A reactor with a tank of the given height and a shaft on its side. */
    private static BioreactorBlockEntity reactor(GameTestHelper helper, int tanks) {
        floor(helper);
        helper.setBlock(MACHINE, ReactorContent.BIOREACTOR.get().defaultBlockState().setValue(BioreactorBlock.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(SHAFT, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        for (int i = 1; i <= tanks; i++) helper.setBlock(MACHINE.above(i), AllBlocks.FLUID_TANK.getDefaultState());
        return helper.getBlockEntity(MACHINE);
    }

    private static void fill(GameTestHelper helper, int amount) {
        FluidTankBlockEntity tank = helper.getBlockEntity(MACHINE.above());
        tank.getControllerBE().getTankInventory().fill(new FluidStack(Sfluids.BILE_FLUID_SOURCE.get(), amount), FluidAction.EXECUTE);
    }

    private static int bile(GameTestHelper helper) {
        FluidTankBlockEntity tank = helper.getBlockEntity(MACHINE.above());
        return tank.getControllerBE().getTankInventory().getFluidAmount();
    }

    private static ItemStack biomass(int count) { return new ItemStack(Sitems.BIOMASS.get(), count); }

    private static IItemHandler items(GameTestHelper helper) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(MACHINE), Direction.WEST);
    }

    private static float shaftSpeed(GameTestHelper helper, BlockPos pos) { return Math.abs(((KineticBlockEntity) helper.getBlockEntity(pos)).getSpeed()); }

    private static <T extends Mob> List<T> around(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(1), Mob::isAlive);
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bioreactorTurnsWithBileAndBiomass(GameTestHelper helper) {
        BioreactorBlockEntity reactor = reactor(helper, 3);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(items(helper).insertItem(0, biomass(5), false).isEmpty(), "biomass was refused");
            helper.assertTrue(items(helper).insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "dirt was eaten");
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(reactor.status() == BioreactorBlockEntity.Status.NO_BILE, "status without bile is " + reactor.status());
            helper.assertTrue(shaftSpeed(helper, SHAFT) == 0, "turns without bile");
            helper.assertTrue(reactor.mass() == 500, "mass is " + reactor.mass());
            fill(helper, 4000);
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(shaftSpeed(helper, SHAFT) == ReactorConfig.REACTOR_SPEED.get(), "the shaft turns at " + shaftSpeed(helper, SHAFT));
            helper.assertTrue(reactor.mass() < 500 && bile(helper) < 4000, "nothing was digested");
            helper.assertTrue(500 - reactor.mass() == 4000 - bile(helper), "mass and bile do not match");
            float stress = reactor.calculateAddedStressCapacity() * ReactorConfig.REACTOR_SPEED.get();
            helper.assertTrue(stress == 3 * ReactorConfig.REACTOR_STRESS_PER_TANK.get(), "three tank blocks give " + stress);
            helper.assertTrue(helper.getBlockState(MACHINE).getValue(BioreactorBlock.ACTIVE), "the maw does not glow");
            helper.assertTrue(reactor.signal() > 0 && reactor.signal() < 15, "comparator signal is " + reactor.signal());
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bioreactorAgainstAMotorOne(GameTestHelper helper) { againstMotor(helper, 64); }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bioreactorAgainstAMotorOther(GameTestHelper helper) { againstMotor(helper, -64); }

    /** Create breaks a generator that is turned against its will. It must not come back while its item drops. */
    private static void againstMotor(GameTestHelper helper, int speed) {
        BioreactorBlockEntity reactor = reactor(helper, 1);
        BlockPos out = SHAFT.offset(SHAFT.subtract(MACHINE));
        Direction toShaft = Direction.fromDelta(MACHINE.getX() - SHAFT.getX(), 0, MACHINE.getZ() - SHAFT.getZ());
        helper.setBlock(out, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, toShaft));
        com.simibubi.create.content.kinetics.base.KineticBlockEntity motor = helper.getBlockEntity(out);
        motor.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(speed);
        fill(helper, 4000);
        helper.runAfterDelay(20, () -> reactor.swallow(biomass(1), 5));
        helper.runAfterDelay(100, () -> {
            int dropped = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds().inflate(2),
                    item -> item.getItem().is(ReactorContent.BIOREACTOR.get().asItem())).size();
            boolean stands = helper.getBlockState(MACHINE).is(ReactorContent.BIOREACTOR.get());
            helper.assertTrue(dropped + (stands ? 1 : 0) == 1, "stands " + stands + ", dropped " + dropped);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bioreactorStopsWhenEmpty(GameTestHelper helper) {
        BioreactorBlockEntity reactor = reactor(helper, 1);
        fill(helper, 4000);
        reactor.swallow(new ItemStack(Items.ROTTEN_FLESH), 1);
        helper.runAfterDelay(45, () -> helper.assertTrue(shaftSpeed(helper, SHAFT) > 0, "does not turn"));
        // 50 mass at 4 a second would last 13 seconds
        helper.runAfterDelay(50, () -> {
            CompoundTag tag = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(tag.getInt("Mass") == reactor.mass() && tag.getInt("Tanks") == 1, "not saved " + tag);
            tag.putInt("Mass", 3);
            reactor.loadWithComponents(tag, helper.getLevel().registryAccess());
        });
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(reactor.mass() == 0 && reactor.status() == BioreactorBlockEntity.Status.NO_MASS, reactor.status() + " with " + reactor.mass());
            helper.assertTrue(shaftSpeed(helper, SHAFT) == 0, "turns without food");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bioreactorMakesFuel(GameTestHelper helper) {
        BioreactorBlockEntity reactor = reactor(helper, 1);
        helper.setBlock(MACHINE.south(), Blocks.REDSTONE_BLOCK);
        fill(helper, 4000);
        CompoundTag tag = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
        tag.putInt("Mass", 500);
        tag.putInt("FuelProgress", ReactorConfig.REACTOR_FUEL_MASS.get() - 1);
        reactor.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(shaftSpeed(helper, SHAFT) == 0, "turns in fuel mode");
            ItemStack fuel = items(helper).extractItem(1, 64, false);
            helper.assertTrue(fuel.is(ReactorContent.BIO_FUEL.get()) && fuel.getCount() == 1, "gave " + fuel);
            helper.assertTrue(items(helper).extractItem(1, 64, false).isEmpty(), "fuel was doubled");
            helper.assertTrue(fuel.getBurnTime(RecipeType.SMELTING) == 3200, "burns for " + fuel.getBurnTime(RecipeType.SMELTING));
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "reactor_burst")
    public static void overfedBioreactorGrowsANest(GameTestHelper helper) {
        BioreactorBlockEntity reactor = reactor(helper, 1);
        helper.setBlock(1, 2, 1, Blocks.CHEST);
        helper.runAfterDelay(30, () -> items(helper).insertItem(0, biomass(20), false));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(reactor.mass() == 2000, "burst without a warning");
            helper.assertTrue(reactor.signal() == 15, "comparator signal is " + reactor.signal());
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(reactor.mass() == 0, "did not burst");
            helper.assertTrue(around(helper, Mound.class).size() == 1, "nests: " + around(helper, Mound.class).size());
            helper.assertBlockPresent(Blocks.CHEST, 1, 2, 1);
            helper.assertBlockPresent(ReactorContent.BIOREACTOR.get(), MACHINE);
            helper.assertBlockPresent(AllBlocks.FLUID_TANK.get(), MACHINE.above());
            helper.assertBlockPresent(AllBlocks.SHAFT.get(), SHAFT);
            helper.killAllEntities();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "reactor_burst")
    public static void noNestNearProtectiveBlocks(GameTestHelper helper) {
        BioreactorBlockEntity reactor = reactor(helper, 1);
        helper.setBlock(MACHINE.below(), AddonBlocks.PURIFYING_BLOCK.get());
        helper.runAfterDelay(30, () -> items(helper).insertItem(0, biomass(20), false));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(reactor.mass() == 0, "did not burst");
            helper.assertTrue(around(helper, Mound.class).isEmpty(), "a nest grew");
            helper.succeed();
        });
    }

    private static FleshEngineBlockEntity engine(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(MACHINE, ReactorContent.FLESH_ENGINE.get().defaultBlockState().setValue(FleshEngineBlock.FACING, Direction.EAST));
        helper.setBlock(SHAFT, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        return helper.getBlockEntity(MACHINE);
    }

    private static void set(GameTestHelper helper, FleshEngineBlockEntity engine, String key, int value) {
        CompoundTag tag = engine.saveWithoutMetadata(helper.getLevel().registryAccess());
        tag.putInt(key, value);
        engine.loadWithComponents(tag, helper.getLevel().registryAccess());
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void fedFleshEngineTurns(GameTestHelper helper) {
        FleshEngineBlockEntity engine = engine(helper);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(engine.mood() == Mood.DORMANT && shaftSpeed(helper, SHAFT) == 0, "a new engine is " + engine.mood());
            helper.assertTrue(items(helper).insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "dirt was eaten");
            ItemStack left = items(helper).insertItem(0, new ItemStack(Items.BEEF, 64), false);
            int meals = ReactorConfig.ENGINE_STOMACH.get() / ReactorConfig.ENGINE_SECONDS_PER_MEAL.get();
            helper.assertTrue(left.getCount() == 64 - meals, "ate " + (64 - left.getCount()));
            helper.assertTrue(items(helper).insertItem(0, left, false).getCount() == left.getCount(), "a full engine still eats");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(shaftSpeed(helper, SHAFT) == ReactorConfig.ENGINE_SPEED.get(), "the shaft turns at " + shaftSpeed(helper, SHAFT));
            helper.assertTrue(engine.satiety() < ReactorConfig.ENGINE_STOMACH.get(), "does not get hungry");
            helper.assertTrue(engine.signal() >= 14, "comparator signal is " + engine.signal());
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 300, batch = "flesh_engine_hungry")
    public static void hungryFleshEngineCallsInfected(GameTestHelper helper) {
        FleshEngineBlockEntity engine = engine(helper);
        engine.feed(1, false);
        Mob mob = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "inf_human"))
                .spawn(helper.getLevel(), helper.absolutePos(new BlockPos(0, 2, 0)), MobSpawnType.SPAWN_EGG);
        // Nothing but the call makes it walk
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        double before = mob.position().distanceTo(helper.absolutePos(MACHINE).getCenter());
        set(helper, engine, "Satiety", 1);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(engine.mood() == Mood.HUNGRY, "it is " + engine.mood());
            helper.assertTrue(shaftSpeed(helper, SHAFT) == ReactorConfig.ENGINE_SPEED.get() / 2F, "a hungry one turns at " + shaftSpeed(helper, SHAFT));
            double after = mob.position().distanceTo(helper.absolutePos(MACHINE).getCenter());
            helper.assertTrue(after < before - 1.5, "the infected went from " + before + " to " + after);
            engine.feed(1, false);
            helper.assertTrue(engine.mood() == Mood.FED, "food did not help");
            mob.discard();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flesh_engine_starved")
    public static void starvedFleshEngineBearsAWormAndSleeps(GameTestHelper helper) {
        starve(helper, 1);
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flesh_engine_starved")
    public static void noWormNearProtectiveBlocks(GameTestHelper helper) {
        starve(helper, 0);
    }

    private static void starve(GameTestHelper helper, int worms) {
        FleshEngineBlockEntity engine = engine(helper);
        if (worms == 0) helper.setBlock(MACHINE.below(), AddonBlocks.PURIFYING_BLOCK.get());
        engine.feed(1, false);
        set(helper, engine, "Satiety", 1);
        helper.runAfterDelay(30, () -> set(helper, engine, "Hunger", ReactorConfig.ENGINE_STARVE_SECONDS.get() - 1));
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(engine.mood() == Mood.DORMANT, "it is " + engine.mood());
            helper.assertTrue(shaftSpeed(helper, SHAFT) == 0, "turns asleep");
            List<FleshWorm> found = around(helper, FleshWorm.class);
            helper.assertTrue(found.size() == worms, "worms: " + found.size());
            for (FleshWorm worm : found) helper.assertTrue(worm.stage() == 1, "stage " + worm.stage());
            helper.killAllEntities();
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void reactorRecipesLoad(GameTestHelper helper) {
        for (String name : List.of("bioreactor", "flesh_engine")) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, name)).isPresent(), name + " has no recipe");
        }
        helper.succeed();
    }
}
