package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.dna.DnaExtractorBlock;
import com.Harbinger.sporeaddon.dna.DnaExtractorBlockEntity;
import com.Harbinger.sporeaddon.dna.DnaExtractorBlockEntity.Status;
import com.Harbinger.sporeaddon.dna.DnaExtractorMenu;
import com.Harbinger.sporeaddon.dna.DnaItem;
import com.Harbinger.sporeaddon.dna.DnaTags;
import com.Harbinger.sporeaddon.dna.ExtractorModuleItem;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.Map;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class DnaGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos POS = new BlockPos(4, 2, 4);
    private static final int CATALYST = DnaExtractorBlockEntity.SLOT_MODULES;
    private static final int RESONANCE = CATALYST + 1;
    private static final int OPTIMIZER = CATALYST + 2;
    /** Rolls that never explode and never succeed. */
    private static final double HIGH = 99.9;

    private static DnaExtractorBlockEntity extractor(GameTestHelper helper) {
        helper.setBlock(POS, AddonBlocks.DNA_EXTRACTOR.get());
        return helper.getBlockEntity(POS);
    }

    private static void fill(DnaExtractorBlockEntity extractor, Item biomaterial, Item loot, int count) {
        extractor.getItems().insertItem(DnaExtractorBlockEntity.SLOT_BIOMATERIAL, new ItemStack(biomaterial, count), false);
        extractor.getItems().insertItem(DnaExtractorBlockEntity.SLOT_LOOT, new ItemStack(loot, count), false);
    }

    private static void charge(DnaExtractorBlockEntity extractor) {
        while (extractor.getEnergyStorage().receiveEnergy(Integer.MAX_VALUE, false) > 0) { }
    }

    private static int count(DnaExtractorBlockEntity extractor, int slot) {
        return extractor.getItems().getStackInSlot(slot).getCount();
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 1e-9, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = EMPTY)
    public static void dnaSuccessGivesMatchingBranch(GameTestHelper helper) {
        Map<DnaBranch, Item> loot = Map.of(DnaBranch.PREDATOR, Items.BONE, DnaBranch.CARAPACE, Items.TURTLE_SCUTE,
                DnaBranch.MOBILITY, Items.PHANTOM_MEMBRANE, DnaBranch.PERCEPTION, Items.SPIDER_EYE);
        loot.forEach((branch, item) -> {
            DnaExtractorBlockEntity extractor = extractor(helper);
            fill(extractor, Sitems.BIOMASS.get(), item, 2);
            helper.assertTrue(count(extractor, 0) == 2 && count(extractor, 1) == 2, branch + ": ingredients were refused");
            extractor.finishCycle(HIGH, 0.0029);
            helper.assertTrue(extractor.getItems().getStackInSlot(DnaExtractorBlockEntity.SLOT_DNA).is(DnaItem.of(branch)), "no DNA of " + branch);
            helper.assertTrue(count(extractor, DnaExtractorBlockEntity.SLOT_SLAG) == 0, "slag next to a success");
            helper.assertTrue(count(extractor, 0) == 1 && count(extractor, 1) == 1, "one of each has to be used up");
            for (int slot = 0; slot < DnaExtractorBlockEntity.SLOTS; slot++) extractor.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            helper.setBlock(POS, Blocks.AIR);
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaFailureGivesSlag(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 1);
        near(helper, extractor.dnaChance(), 0.003, "common chance");
        extractor.finishCycle(HIGH, 0.0031);
        helper.assertTrue(count(extractor, DnaExtractorBlockEntity.SLOT_DNA) == 0, "DNA above the chance");
        helper.assertTrue(extractor.getItems().getStackInSlot(DnaExtractorBlockEntity.SLOT_SLAG).is(AddonItems.BIO_SLAG.get()), "no slag");

        fill(extractor, Sitems.AMALGAMATED_HEART.get(), Items.BONE, 2);
        near(helper, extractor.dnaChance(), 0.3, "rare chance");
        extractor.finishCycle(HIGH, 0.31);
        helper.assertTrue(count(extractor, DnaExtractorBlockEntity.SLOT_SLAG) == 2, "slag does not stack");
        extractor.finishCycle(HIGH, 0.29);
        helper.assertTrue(count(extractor, DnaExtractorBlockEntity.SLOT_DNA) == 1, "no DNA below the rare chance");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaInputsFollowTags(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        helper.assertTrue(!extractor.getItems().isItemValid(0, new ItemStack(Items.BONE)), "bone is not a biomaterial");
        helper.assertTrue(!extractor.getItems().isItemValid(1, new ItemStack(Items.DIRT)), "dirt has no DNA");
        helper.assertTrue(DnaTags.isBiomaterial(new ItemStack(Sitems.MUTATED_FIBER.get())), "Spore's own body parts tag is not used");
        helper.assertTrue(!DnaTags.isRare(new ItemStack(Sitems.MUTATED_FIBER.get())), "fibre is rare");
        IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(POS), null);
        helper.assertTrue(pipe != null && pipe.getSlots() == 4, "pipes see the module slots");
        pipe.insertItem(1, new ItemStack(Items.BONE), false);
        helper.assertTrue(count(extractor, 1) == 1 && pipe.extractItem(1, 1, false).isEmpty(), "pipes may fill inputs but not empty them");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaExplosionLeavesSprout(GameTestHelper helper) {
        helper.setBlock(POS.east(), Blocks.GLASS);
        DnaExtractorBlockEntity extractor = extractor(helper);
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 5);
        extractor.getItems().insertItem(RESONANCE, new ItemStack(AddonItems.RESONANCE_MODULE.get(), 3), false);
        extractor.finishCycle(30, 50);
        helper.assertBlockPresent(AddonBlocks.DNA_EXTRACTOR.get(), POS);
        extractor.finishCycle(29.9, 0);
        helper.assertBlockPresent(AddonBlocks.FUNGAL_SPROUT.get(), POS);
        helper.assertBlockPresent(Blocks.GLASS, POS.east());
        helper.assertItemEntityCountIs(Items.BONE, POS, 3, 3);
        helper.assertItemEntityCountIs(AddonItems.RESONANCE_MODULE.get(), POS, 3, 3);
        helper.assertItemEntityCountIs(AddonItems.DNA_EXTRACTOR.get(), POS, 3, 1);
        helper.assertItemEntityNotPresent(AddonItems.PREDATOR_DNA.get(), POS, 3);
        helper.setBlock(POS, Blocks.AIR); // otherwise it grows into a nest next to the other tests
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 1400)
    public static void dnaSproutBecomesNest(GameTestHelper helper) {
        helper.setBlock(POS.below(), Blocks.STONE);
        helper.setBlock(POS, AddonBlocks.FUNGAL_SPROUT.get());
        helper.runAfterDelay(1190, () -> {
            helper.assertBlockPresent(AddonBlocks.FUNGAL_SPROUT.get(), POS);
            helper.assertEntityNotPresent(Sentities.MOUND.get());
        });
        helper.runAfterDelay(1210, () -> {
            helper.assertBlockNotPresent(AddonBlocks.FUNGAL_SPROUT.get(), POS);
            helper.assertEntityPresent(Sentities.MOUND.get());
            helper.getEntities(Sentities.MOUND.get()).forEach(Mound::discard);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void dnaRedstoneAndButtonStopTheMachine(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 1);
        charge(extractor);
        int full = extractor.getEnergyStorage().getEnergyStored();
        helper.setBlock(POS.above(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(extractor.status() == Status.REDSTONE, "status with a signal is " + extractor.status());
        int[] paused = new int[1];
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(extractor.getProgress() == 0, "works with a redstone signal");
                    helper.assertTrue(extractor.getEnergyStorage().getEnergyStored() == full, "uses energy with a redstone signal");
                    helper.setBlock(POS.above(), Blocks.AIR);
                })
                .thenExecuteAfter(10, () -> {
                    paused[0] = extractor.getProgress();
                    helper.assertTrue(paused[0] > 0, "does not start again without the signal");
                    helper.assertBlockProperty(POS, DnaExtractorBlock.LIT, true);
                    ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
                    var menu = new DnaExtractorMenu(1, player.getInventory(), extractor, extractor.dataAccess);
                    helper.assertTrue(menu.isTurnedOn() && menu.getCapacity() == full, "menu shows wrong values");
                    menu.clickMenuButton(player, DnaExtractorMenu.BUTTON_TOGGLE);
                    helper.assertTrue(menu.getStatus() == Status.TURNED_OFF, "button did not turn it off");
                })
                .thenExecuteAfter(15, () -> {
                    helper.assertTrue(extractor.getProgress() == paused[0], "works while turned off");
                    helper.assertBlockProperty(POS, DnaExtractorBlock.LIT, false);
                    extractor.setEnabled(true);
                })
                .thenExecuteAfter(5, () -> helper.assertTrue(extractor.getProgress() > paused[0], "does not resume"))
                .thenSucceed();
    }

    @GameTest(template = EMPTY)
    public static void dnaModuleLimits(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        var items = extractor.getItems();
        ItemStack left = items.insertItem(RESONANCE, new ItemStack(AddonItems.RESONANCE_MODULE.get(), 5), false);
        helper.assertTrue(left.getCount() == 1 && count(extractor, RESONANCE) == 4, "more than 4 resonance modules fit");
        helper.assertTrue(items.insertItem(CATALYST, new ItemStack(AddonItems.RESONANCE_MODULE.get()), false).getCount() == 1,
                "a fifth resonance module fits into another slot");
        near(helper, extractor.dnaChance(), 40.003, "4 resonance modules");
        items.insertItem(CATALYST, new ItemStack(AddonItems.NETHER_CATALYST.get()), false);
        near(helper, extractor.dnaChance(), 42.503, "with a catalyst");
        items.insertItem(CATALYST, new ItemStack(AddonItems.NETHER_CATALYST.get(), 10), false);
        near(helper, extractor.dnaChance(), 50.003, "with every module");

        // Even a stack put there some other way does not count beyond the limit
        items.setStackInSlot(RESONANCE, new ItemStack(AddonItems.RESONANCE_MODULE.get(), 9));
        helper.assertTrue(extractor.moduleCount(ExtractorModuleItem.Type.RESONANCE) == 4, "limit ignored");

        helper.assertTrue(extractor.energyPerTick() == 500 && extractor.cycleTicks() == 100, "wrong base numbers");
        items.insertItem(OPTIMIZER, new ItemStack(AddonItems.ENERGY_OPTIMIZER.get(), 3), false);
        helper.assertTrue(count(extractor, OPTIMIZER) == 1, "more than one optimizer fits");
        helper.assertTrue(extractor.energyPerTick() == 300, "optimizer: " + extractor.energyPerTick() + " FE per tick");
        helper.assertTrue(extractor.cycleTicks() == 125, "optimizer: " + extractor.cycleTicks() + " ticks");
        helper.succeed();
    }

    private static double explosionChance;

    @BeforeBatch(batch = "dna_cycle")
    public static void withoutExplosions(ServerLevel level) {
        explosionChance = AddonConfig.EXPLOSION_CHANCE.get();
        AddonConfig.EXPLOSION_CHANCE.set(0.0);
    }

    @AfterBatch(batch = "dna_cycle")
    public static void withExplosions(ServerLevel level) {
        AddonConfig.EXPLOSION_CHANCE.set(explosionChance);
    }

    private static void runCycle(GameTestHelper helper, DnaExtractorBlockEntity extractor, int ticks, int energyUsed) {
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 1);
        charge(extractor);
        int before = extractor.getEnergyStorage().getEnergyStored();
        helper.runAfterDelay(ticks - 5, () -> helper.assertTrue(count(extractor, 0) == 1, "finished too early"));
        helper.runAfterDelay(ticks + 5, () -> {
            helper.assertTrue(count(extractor, 0) == 0 && count(extractor, 1) == 0, "ingredients are still there");
            helper.assertTrue(count(extractor, DnaExtractorBlockEntity.SLOT_DNA) + count(extractor, DnaExtractorBlockEntity.SLOT_SLAG) == 1, "no result");
            int used = before - extractor.getEnergyStorage().getEnergyStored();
            helper.assertTrue(used == energyUsed, "expected " + energyUsed + " FE, used " + used);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "dna_cycle", timeoutTicks = 200)
    public static void dnaCycleUsesEnergy(GameTestHelper helper) {
        runCycle(helper, extractor(helper), 100, 50_000);
    }

    @GameTest(template = EMPTY, batch = "dna_cycle", timeoutTicks = 200)
    public static void dnaOptimizedCycleUsesLessEnergy(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        extractor.getItems().insertItem(OPTIMIZER, new ItemStack(AddonItems.ENERGY_OPTIMIZER.get()), false);
        runCycle(helper, extractor, 125, 37_500);
    }

    @GameTest(template = EMPTY)
    public static void dnaMachineWaitsWhenItCannotWork(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        helper.assertTrue(extractor.status() == Status.NO_INPUT, "empty machine: " + extractor.status());
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 1);
        helper.assertTrue(extractor.status() == Status.NO_ENERGY, "machine without energy: " + extractor.status());
        charge(extractor);
        helper.assertTrue(extractor.status() == Status.WORKING, "ready machine: " + extractor.status());
        extractor.getItems().setStackInSlot(DnaExtractorBlockEntity.SLOT_DNA, new ItemStack(AddonItems.MOBILITY_DNA.get()));
        helper.assertTrue(extractor.status() == Status.OUTPUT_FULL, "DNA of another branch is in the way: " + extractor.status());
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaExtractorSurvivesSaving(GameTestHelper helper) {
        DnaExtractorBlockEntity extractor = extractor(helper);
        fill(extractor, Sitems.BIOMASS.get(), Items.BONE, 7);
        charge(extractor);
        extractor.setEnabled(false);
        var registries = helper.getLevel().registryAccess();
        var copy = new DnaExtractorBlockEntity(helper.absolutePos(POS), extractor.getBlockState());
        copy.loadWithComponents(extractor.saveWithoutMetadata(registries), registries);
        helper.assertTrue(!copy.isEnabled(), "turned on after loading");
        helper.assertTrue(count(copy, 0) == 7 && count(copy, 1) == 7, "items were lost");
        helper.assertTrue(copy.getEnergyStorage().getEnergyStored() == extractor.getEnergyStorage().getEnergyStored(), "energy was lost");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaItemAddsToPlayer(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        SymbiosisData before = Symbiosis.get(player);
        try {
            Symbiosis.set(player, SymbiosisData.NONE.withDna(DnaBranch.CARAPACE, 2));
            ItemStack stack = new ItemStack(AddonItems.CARAPACE_DNA.get(), 3);
            stack.getItem().finishUsingItem(stack, helper.getLevel(), player);
            helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.CARAPACE) == 3, "DNA was not added");
            helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.PREDATOR) == 0, "wrong branch");
            helper.assertTrue(stack.getCount() == 2, "the item was not used up");
        } finally {
            Symbiosis.set(player, before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void dnaRecipesAndLootLoad(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        for (String name : new String[]{"dna_extractor", "nether_catalyst", "resonance_module", "energy_optimizer"}) {
            helper.assertTrue(server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, name)).isPresent(),
                    "recipe " + name + " did not load");
        }
        for (var block : new net.minecraft.world.level.block.Block[]{AddonBlocks.DNA_EXTRACTOR.get(), AddonBlocks.FUNGAL_SPROUT.get()}) {
            helper.assertTrue(server.reloadableRegistries().getLootTable(block.getLootTable()) != net.minecraft.world.level.storage.loot.LootTable.EMPTY,
                    block + " has no loot table");
        }
        helper.succeed();
    }
}
