package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.antigen.AntigenContent;
import com.Harbinger.sporeaddon.industry.defence.DefenceContent;
import com.Harbinger.sporeaddon.industry.defence.SprayerBlock;
import com.Harbinger.sporeaddon.protection.Protection;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class AntigenGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    private static ItemStack antigen(int damage) {
        ItemStack stack = new ItemStack(AntigenContent.ANTIGEN.get());
        stack.setDamageValue(damage);
        return stack;
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, block);
    }

    private static int count(GameTestHelper helper, Block block) {
        int found = 0;
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) if (helper.getBlockState(new BlockPos(x, 1, z)).is(block)) found++;
        return found;
    }

    private static ItemStack use(GameTestHelper helper, ItemStack stack, BlockPos pos) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false)));
        return player.getMainHandItem();
    }

    @GameTest(template = EMPTY)
    public static void antigenCleansTheGroundAndWearsOut(GameTestHelper helper) {
        floor(helper, Sblocks.INFESTED_DIRT.get());
        helper.setBlock(CENTER.above(), Sblocks.BIOMASS_BLOCK.get());
        helper.setBlock(CENTER.above().east(), Blocks.CHEST);
        ItemStack left = use(helper, antigen(0), CENTER);
        helper.assertTrue(count(helper, Sblocks.INFESTED_DIRT.get()) == 0, count(helper, Sblocks.INFESTED_DIRT.get()) + " infested blocks left");
        helper.assertBlockPresent(Blocks.AIR, CENTER.above());
        helper.assertBlockPresent(Blocks.CHEST, CENTER.above().east());
        helper.assertTrue(left.getDamageValue() == 1, "damage is " + left.getDamageValue());
        helper.assertTrue(use(helper, left, CENTER).getDamageValue() == 1, "a charge was spent on clean ground");
        floor(helper, Sblocks.INFESTED_DIRT.get());
        helper.assertTrue(use(helper, antigen(AntigenContent.USES - 1), CENTER).isEmpty(), "it never breaks");
        helper.succeed();
    }

    /** The whole way through a real brewing stand. */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void brewingTakesOnlyACharge(GameTestHelper helper) {
        helper.setBlock(CENTER, Blocks.BREWING_STAND);
        BrewingStandBlockEntity stand = helper.getBlockEntity(CENTER);
        for (int i = 0; i < 3; i++) stand.setItem(i, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.AWKWARD));
        stand.setItem(3, antigen(0));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) helper.assertTrue(holds(stand.getItem(i), AntigenContent.POTION), "bottle " + i + " holds " + stand.getItem(i).getHoverName().getString());
            helper.assertTrue(stand.getItem(3).is(AntigenContent.ANTIGEN.get()) && stand.getItem(3).getDamageValue() == 1, "left is " + stand.getItem(3));
            var brewing = helper.getLevel().potionBrewing();
            helper.assertTrue(holds(brewing.mix(new ItemStack(Items.REDSTONE), stand.getItem(0)), AntigenContent.LONG_POTION), "no long potion");
            helper.assertTrue(holds(brewing.mix(new ItemStack(Items.GLOWSTONE_DUST), stand.getItem(0)), AntigenContent.STRONG_POTION), "no strong potion");
        });
    }

    private static boolean holds(ItemStack stack, Holder<Potion> potion) {
        return stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion);
    }

    @GameTest(template = EMPTY)
    public static void mixingAndCraftingTakeOnlyACharge(GameTestHelper helper) {
        helper.setBlock(CENTER, AllBlocks.BASIN.getDefaultState());
        BasinBlockEntity basin = helper.getBlockEntity(CENTER);
        var recipes = helper.getLevel().getRecipeManager();
        var mixing = recipes.byKey(ResourceLocation.fromNamespaceAndPath("sporeaddon", "mixing/antigen_solution"));
        helper.assertTrue(mixing.isPresent(), "no mixing recipe");
        basin.getInputInventory().setItem(0, antigen(3));
        helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(CENTER), null)
                .fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(BasinRecipe.apply(basin, mixing.get().value()), "the basin does not mix");
        ItemStack left = basin.getOutputInventory().getItem(0);
        helper.assertTrue(left.is(AntigenContent.ANTIGEN.get()) && left.getDamageValue() == 4, "the basin leaves " + left);

        var blaster = recipes.byKey(ResourceLocation.fromNamespaceAndPath("sporeaddon", "blaster_cleaner")).orElseThrow().value();
        helper.assertTrue(blaster.getResultItem(helper.getLevel().registryAccess()).is(AddonItems.BLASTER_CLEANER.get())
                && blaster.getIngredients().stream().anyMatch(part -> part.test(antigen(5))), "the blaster needs no antigen");
        helper.assertTrue(antigen(0).getCraftingRemainingItem().getDamageValue() == 1, "crafting eats the antigen");
        helper.assertTrue(!antigen(AntigenContent.USES - 1).hasCraftingRemainingItem(), "the last charge lasts forever");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void antigenInASprayerBeatsAntiseptic(GameTestHelper helper) {
        floor(helper, Sblocks.BIOMASS_BLOCK.get());
        BlockPos nozzle = new BlockPos(4, 5, 4);
        helper.setBlock(nozzle, DefenceContent.SPRAYER.get().defaultBlockState().setValue(SprayerBlock.FACING, Direction.DOWN));
        helper.assertTrue(use(helper, antigen(0), nozzle).getDamageValue() == 1, "the sprayer did not take it");
        helper.succeedWhen(() -> {
            helper.assertTrue(count(helper, Blocks.AIR) >= 9, "gone: " + count(helper, Blocks.AIR));
            helper.assertTrue(count(helper, Sblocks.FROST_BURNED_BIOMASS.get()) == 0, "flesh is only frozen");
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void purificationCuresAndBurns(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        pig.addEffect(new MobEffectInstance(Seffects.MYCELIUM, 6000));
        pig.addEffect(new MobEffectInstance(AntigenContent.PURIFICATION, 400));
        helper.assertTrue(!pig.hasEffect(Seffects.MYCELIUM), "not cured");
        pig.addEffect(new MobEffectInstance(Seffects.MYCELIUM, 6000));
        helper.assertTrue(!pig.hasEffect(Seffects.MYCELIUM), "infected again");
        EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("spore:inf_human"));
        LivingEntity infected = (LivingEntity) type.spawn(helper.getLevel(), helper.absolutePos(new BlockPos(6, 2, 6)), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG);
        infected.addEffect(new MobEffectInstance(AntigenContent.PURIFICATION, 400));
        float health = infected.getHealth();
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(infected.getHealth() < health, "the infected is not hurt");
            helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "the pig is hurt");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void splashPotionCleansTheGround(GameTestHelper helper) {
        floor(helper, Sblocks.INFESTED_DIRT.get());
        ThrownPotion thrown = new ThrownPotion(EntityType.POTION, helper.getLevel());
        thrown.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, AntigenContent.POTION));
        thrown.setPos(helper.absolutePos(CENTER.above(3)).getCenter());
        helper.getLevel().addFreshEntity(thrown);
        helper.succeedWhen(() -> helper.assertTrue(count(helper, Sblocks.INFESTED_DIRT.get()) < 40, count(helper, Sblocks.INFESTED_DIRT.get()) + " infested blocks left"));
    }

    /** As rare as a book of Infinity in a dungeon chest, which is 0.4 %. */
    @GameTest(template = EMPTY)
    public static void readyAntigenIsVeryRare(GameTestHelper helper) {
        var level = helper.getLevel();
        var table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath("sporeaddon", "chests/antigen_bunker")));
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, helper.absolutePos(CENTER).getCenter())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        int found = 0;
        for (int seed = 1; seed <= 10000; seed++) {
            for (ItemStack stack : table.getRandomItems(params, seed)) if (stack.is(AntigenContent.ANTIGEN.get())) found++;
        }
        helper.assertTrue(found >= 15 && found <= 70, found + " antigens in 10000 chests");
        helper.succeed();
    }

    /** The bunker of the real template: everything on the ground around it is out of reach of the infection. */
    @GameTest(template = EMPTY, batch = "bunker")
    public static void bunkerStandsOnCleanGround(GameTestHelper helper) {
        var level = helper.getLevel();
        var template = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("sporeaddon", "antigen_bunker")).orElseThrow();
        BlockPos start = helper.absolutePos(new BlockPos(0, 40, 0));
        template.placeInWorld(level, start, start, new StructurePlaceSettings(), level.random, Block.UPDATE_ALL);
        int grass = 0;
        for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(16, 8, 18))) {
            if (level.getBlockState(pos).is(Blocks.GRASS_BLOCK) || level.getBlockState(pos).is(Blocks.COARSE_DIRT)) {
                grass++;
                helper.assertTrue(Protection.covers(level, pos), "open to the infection: " + pos.subtract(start));
                helper.assertTrue(!level.setBlock(pos, Sblocks.INFESTED_DIRT.get().defaultBlockState(), Block.UPDATE_ALL), "infected: " + pos.subtract(start));
            }
        }
        helper.assertTrue(grass > 60, "only " + grass + " blocks of ground");
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(start.offset(8, 1, 4));
        helper.assertTrue(chest.getLootTable() != null, "the chest is empty");
        Set<net.minecraft.world.item.Item> seen = new HashSet<>();
        for (int seed = 1; seed <= 40; seed++) {
            chest.clearContent();
            chest.setLootTable(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("sporeaddon", "chests/antigen_bunker")), seed);
            chest.unpackLootTable(null);
            boolean culture = false;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                seen.add(chest.getItem(i).getItem());
                culture |= chest.getItem(i).is(AntigenContent.CULTURE.get());
            }
            helper.assertTrue(culture, "no culture with seed " + seed);
        }
        helper.assertTrue(seen.contains(AntigenContent.CASING.get()) && seen.contains(AntigenContent.STABILIZER.get()), "parts are missing");
        for (BlockPos pos : BlockPos.betweenClosed(start, start.offset(16, 8, 18))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);

        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var bunker = structures.get(ResourceLocation.fromNamespaceAndPath("sporeaddon", "antigen_bunker"));
        helper.assertTrue(bunker != null && bunker.biomes().stream().anyMatch(biome -> biome.is(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS)), "not in mushroom fields");
        helper.succeed();
    }
}
