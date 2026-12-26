package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.FactoryNoise;
import com.Harbinger.sporeaddon.industry.InfectedCargo;
import com.Harbinger.sporeaddon.industry.MachineInfection;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.util.InfectionCleaner;
import com.Harbinger.sporeaddon.util.SporeMobs;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.stream.IntStream;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class CreateInfectionGameTests {
    private static final String EMPTY = "gametest_empty";

    /** A creative motor at x 1 that turns shafts from x 2 to x 5. */
    private static void line(GameTestHelper helper, int z) {
        helper.setBlock(new BlockPos(1, 2, z), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.EAST));
        for (int x = 2; x <= 5; x++) {
            helper.setBlock(new BlockPos(x, 2, z), AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        }
    }

    private static KineticBlockEntity machine(GameTestHelper helper, int x, int z) {
        return (KineticBlockEntity) helper.getBlockEntity(new BlockPos(x, 2, z));
    }

    @GameTest(template = EMPTY)
    public static void fleshTakesStressAndJams(GameTestHelper helper) {
        line(helper, 4);
        helper.runAfterDelay(10, () -> {
            KineticBlockEntity shaft = machine(helper, 4, 4), last = machine(helper, 5, 4);
            float speed = Math.abs(last.getSpeed());
            helper.assertTrue(speed > 0, "The line should turn");
            helper.assertTrue(shaft.getOrCreateNetwork().calculateStress() == 0, "Clean shafts take no stress");
            MachineInfection.set(shaft, 50);
            helper.assertTrue(Math.abs(shaft.getOrCreateNetwork().calculateStress() - 4 * speed) < 0.01, "Half overgrown takes 4 per rpm");
            helper.assertTrue(last.getSpeed() != 0, "It still turns");
            MachineInfection.set(shaft, 100);
            helper.assertTrue(last.isOverStressed() && last.getSpeed() == 0, "One jammed shaft stops everything");

            CompoundTag saved = shaft.saveWithFullMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(MachineInfection.overgrowth(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(shaft.getBlockPos(),
                    shaft.getBlockState(), saved, helper.getLevel().registryAccess())) == 100, "The flesh is saved");

            InfectionCleaner.cleanFully(helper.getLevel(), shaft.getBlockPos(), false);
            helper.assertTrue(MachineInfection.overgrowth(shaft) == 0 && last.getSpeed() != 0, "Cleaning frees it");
            helper.assertTrue(shaft.getOrCreateNetwork().calculateStress() == 0, "And leaves no stress behind");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void fleshGrowsOnlyNearInfection(GameTestHelper helper) {
        line(helper, 4);
        KineticBlockEntity shaft = machine(helper, 4, 4);
        for (int i = 0; i < 100; i++) MachineInfection.grow(helper.getLevel(), shaft);
        helper.assertTrue(MachineInfection.overgrowth(shaft) == 0, "Nothing grows in a clean place");

        for (int x = 3; x <= 5; x++) for (int z = 5; z <= 6; z++) helper.setBlock(x, 2, z, Sblocks.BIOMASS_BLOCK.get());
        for (int i = 0; i < 3000; i++) MachineInfection.grow(helper.getLevel(), shaft);
        helper.assertTrue(MachineInfection.overgrowth(shaft) == 100, "Biomass infects the shaft, got " + MachineInfection.overgrowth(shaft));

        MachineInfection.set(shaft, 0);
        helper.setBlock(4, 1, 4, AddonBlocks.PURIFYING_BLOCK.get());
        for (int i = 0; i < 100; i++) MachineInfection.grow(helper.getLevel(), shaft);
        helper.assertTrue(MachineInfection.overgrowth(shaft) == 0, "Protective blocks keep machines clean");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void axeAndDisinfectorCleanMachines(GameTestHelper helper) {
        line(helper, 4);
        BlockPos pos = new BlockPos(4, 2, 4);
        KineticBlockEntity shaft = machine(helper, 4, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineInfection.set(shaft, 60);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        net.neoforged.neoforge.common.CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, helper.absolutePos(pos), hit(helper, pos));
        helper.assertTrue(MachineInfection.overgrowth(shaft) == 35 && player.getMainHandItem().getDamageValue() == 1, "An axe scrapes 25 percent off");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AddonItems.DISINFECTOR.get()));
        net.neoforged.neoforge.common.CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, helper.absolutePos(pos), hit(helper, pos));
        helper.assertTrue(MachineInfection.overgrowth(shaft) == 0 && player.getMainHandItem().isEmpty(), "A disinfector removes all of it");
        helper.succeed();
    }

    private static net.minecraft.world.phys.BlockHitResult hit(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return new net.minecraft.world.phys.BlockHitResult(at.getCenter(), Direction.UP, at, false);
    }

    @GameTest(template = EMPTY, timeoutTicks = 300)
    public static void fanWithWaterWashesMachines(GameTestHelper helper) {
        // The fan blows east through water at x 3 onto a shaft line at x 5
        helper.setBlock(new BlockPos(1, 2, 4), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(2, 2, 4), AllBlocks.ENCASED_FAN.getDefaultState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(3, 2, 4), Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        helper.setBlock(new BlockPos(5, 2, 4), AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        KineticBlockEntity shaft = machine(helper, 5, 4);
        MachineInfection.set(shaft, 30);
        helper.succeedWhen(() -> helper.assertTrue(MachineInfection.overgrowth(shaft) == 0, "Left: " + MachineInfection.overgrowth(shaft)));
    }

    @GameTest(template = EMPTY)
    public static void woolMufflesMachines(GameTestHelper helper) {
        line(helper, 4);
        helper.setBlock(new BlockPos(6, 2, 4), AllBlocks.ENCASED_FAN.getDefaultState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.runAfterDelay(10, () -> {
            List<KineticBlockEntity> line = IntStream.rangeClosed(2, 6).mapToObj(x -> machine(helper, x, 4)).toList();
            FactoryNoise.Noise loud = FactoryNoise.measure(helper.getLevel(), line, helper.absolutePos(new BlockPos(4, 2, 4)));
            helper.assertTrue(loud.amount() > 0 && helper.absolutePos(new BlockPos(6, 2, 4)).equals(loud.source()), "The fan is the loudest");
            for (int x = 2; x <= 6; x++) helper.setBlock(x, 3, 4, Blocks.WHITE_WOOL);
            float quiet = FactoryNoise.measure(helper.getLevel(), line, helper.absolutePos(new BlockPos(4, 2, 4))).amount();
            helper.assertTrue(Math.abs(quiet - loud.amount() / 10) < 0.001, "Wool leaves a tenth: " + quiet + " of " + loud.amount());
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "factory_raid")
    public static void noiseBringsInfected(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.assertTrue(FactoryNoise.raid(helper.getLevel(), center) == 0, "The game rule against spawning counts");
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) helper.getLevel().getChunk((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
        var spawning = helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING);
        spawning.set(true, helper.getLevel().getServer());
        int came = 0;
        for (int i = 0; i < 20 && came == 0; i++) came = FactoryNoise.raid(helper.getLevel(), center);
        spawning.set(false, helper.getLevel().getServer());
        List<Mob> mobs = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(center).inflate(60),
                mob -> SporeMobs.isSpore(mob) && mob.getSpawnType() == net.minecraft.world.entity.MobSpawnType.EVENT);
        int found = mobs.size();
        boolean far = mobs.stream().allMatch(mob -> mob.position().distanceTo(center.getCenter()) > 20);
        mobs.forEach(Mob::discard);
        helper.assertTrue(came > 0 && found == came, "Came " + came + ", found " + found);
        helper.assertTrue(far, "They come from afar");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void biomassSpoilsFoodInStorage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, Blocks.BARREL);
        helper.assertTrue(helper.getBlockState(pos).is(InfectedCargo.STORAGE) && AllBlocks.ITEM_VAULT.getDefaultState().is(InfectedCargo.STORAGE),
                "Barrels and vaults are storage");
        BarrelBlockEntity barrel = helper.getBlockEntity(pos);
        barrel.setItem(0, new ItemStack(Sitems.BIOMASS.get(), 64));
        barrel.setItem(1, new ItemStack(Items.BREAD, 10));
        barrel.setItem(2, new ItemStack(Items.DIAMOND, 5));
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, barrel.getBlockPos(), null);
        for (int i = 0; i < 10; i++) InfectedCargo.spoil(helper.getLevel(), barrel.getBlockPos(), items);
        helper.assertTrue(barrel.countItem(Items.BREAD) == 0 && barrel.countItem(Sitems.BIOMASS.get()) == 74, "All bread turns into biomass");
        helper.assertTrue(barrel.countItem(Items.DIAMOND) == 5, "Other things are safe");
        helper.assertTrue(!InfectedCargo.spoil(helper.getLevel(), barrel.getBlockPos(), items), "Nothing is left to spoil");

        helper.assertTrue(!InfectedCargo.isSealed(helper.getLevel(), barrel), "An ordinary barrel is open");
        helper.setBlock(4, 1, 4, AddonBlocks.STERILE_BLOCK.get());
        helper.assertTrue(InfectedCargo.isSealed(helper.getLevel(), barrel), "A sterile block seals it");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void wormHatchesInCargo(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, Blocks.BARREL);
        BarrelBlockEntity barrel = helper.getBlockEntity(pos);
        barrel.setItem(0, new ItemStack(Sitems.BIOMASS.get(), 64));
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, barrel.getBlockPos(), null);
        helper.assertTrue(InfectedCargo.hatch(helper.getLevel(), barrel.getBlockPos(), items), "A worm should hatch");
        List<FleshWorm> worms = helper.getLevel().getEntitiesOfClass(FleshWorm.class, new AABB(barrel.getBlockPos()).inflate(4));
        helper.assertTrue(worms.size() == 1 && worms.getFirst().stage() == 1, "One small worm");
        helper.assertTrue(barrel.countItem(Sitems.BIOMASS.get()) == 48, "It has eaten 16");
        worms.forEach(FleshWorm::discard);
        helper.succeed();
    }
}
