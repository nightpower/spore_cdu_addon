package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Recipes.GraftingRecipe;
import com.Harbinger.Spore.Recipes.SurgeryRecipe;
import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgrade;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgradeContainer;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgradeWrapper;
import com.Harbinger.sporeaddon.disinfection.DisinfectionContent;
import com.Harbinger.sporeaddon.disinfection.DisinfectionStationBlock;
import com.Harbinger.sporeaddon.disinfection.DisinfectionStationBlockEntity;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The disinfection station and the surgery table in a backpack. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class SurgeryGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos STATION = new BlockPos(4, 2, 4);

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.moveTo(helper.absolutePos(STATION.above()).getBottomCenter());
        player.getInventory().clearContent();
        return player;
    }

    private static void overload(ServerPlayer player, float overload) {
        Symbiosis.set(player, new SymbiosisData(true, overload, 0, Map.of(), Map.of("claws", 2)));
    }

    @GameTest(template = EMPTY)
    public static void stationTreatsWhileItHasSupplies(GameTestHelper helper) {
        helper.setBlock(STATION, DisinfectionContent.STATION.get());
        DisinfectionStationBlockEntity station = helper.getBlockEntity(STATION);
        ServerPlayer player = player(helper, "station_patient");
        overload(player, 80);
        helper.assertFalse(station.treat(player), "an empty station worked");
        helper.assertTrue(Symbiosis.get(player).overload() == 80, "an empty station changed the overload");

        var pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(STATION), null);
        for (Item item : List.of(Items.GOLDEN_APPLE, Sitems.SYMBIOTIC_REAGENT.get(), Sitems.ICE_CANISTER.get())) {
            helper.assertBlockProperty(STATION, DisinfectionStationBlock.LIT, false);
            ItemStack rest = new ItemStack(item);
            for (int slot = 0; slot < pipe.getSlots(); slot++) rest = pipe.insertItem(slot, rest, false);
            helper.assertTrue(rest.isEmpty(), item + " did not go in");
        }
        for (int slot = 0; slot < pipe.getSlots(); slot++) {
            helper.assertTrue(pipe.extractItem(slot, 1, true).isEmpty(), "a pipe can take supplies out");
            helper.assertFalse(pipe.isItemValid(slot, new ItemStack(Items.APPLE)), "takes an apple");
        }
        helper.assertBlockProperty(STATION, DisinfectionStationBlock.LIT, true);

        int treatments = DisinfectionContent.treatmentsPerSet();
        for (int i = 0; i < treatments; i++) {
            overload(player, 60);
            helper.assertTrue(station.treat(player), "treatment " + i + " failed");
            helper.assertTrue(Symbiosis.get(player).overload() == 0, "overload is still there");
            helper.assertTrue(Symbiosis.get(player).mutationLevel("claws") == 2, "a mutation was lost");
            helper.assertFalse(station.treat(player), "used up a charge for nothing");
            helper.assertTrue(station.treatments() == treatments - 1 - i, "left " + station.treatments());
        }
        overload(player, 60);
        helper.assertFalse(station.treat(player), "works without supplies");
        helper.assertBlockProperty(STATION, DisinfectionStationBlock.LIT, false);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void brokenStationDropsSupplies(GameTestHelper helper) {
        helper.setBlock(STATION, DisinfectionContent.STATION.get());
        DisinfectionStationBlockEntity station = helper.getBlockEntity(STATION);
        station.getItems().setStackInSlot(DisinfectionStationBlockEntity.SLOT_ICE, new ItemStack(Sitems.ICE_CANISTER.get(), 3));
        helper.destroyBlock(STATION);
        helper.assertItemEntityCountIs(Sitems.ICE_CANISTER.get(), STATION, 3, 3);
        helper.succeed();
    }

    private static BackpackContainer openBackpack(ServerPlayer player) {
        ItemStack backpack = new ItemStack(ModItems.BACKPACK.get());
        var wrapper = BackpackWrapper.fromStack(backpack);
        wrapper.setContentsUuid(UUID.randomUUID());
        ItemStack upgrade = new ItemStack(SurgeryUpgrade.ITEM.get());
        if (!wrapper.getUpgradeHandler().isItemValid(0, upgrade)) throw new GameTestAssertException("the upgrade does not fit into a backpack");
        wrapper.getUpgradeHandler().setStackInSlot(0, upgrade);
        player.getInventory().setItem(0, backpack);
        return reopen(player);
    }

    private static BackpackContainer reopen(ServerPlayer player) {
        BackpackContainer menu = new BackpackContainer(1, player, new BackpackContext.Item("main", 0));
        player.containerMenu = menu;
        return menu;
    }

    private static SurgeryUpgradeContainer table(GameTestHelper helper, BackpackContainer menu) {
        var table = menu.getUpgradeContainers().values().stream().filter(SurgeryUpgradeContainer.class::isInstance).findFirst();
        helper.assertTrue(table.isPresent(), "the backpack has no surgery tab");
        return (SurgeryUpgradeContainer) table.get();
    }

    private static void lay(SurgeryUpgradeContainer table, RecipeHolder<?> recipe, boolean max) {
        CompoundTag data = new CompoundTag();
        data.putString("recipe", recipe.id().toString());
        data.putBoolean("max", max);
        table.handlePacket(data);
    }

    private static int count(ServerPlayer player, BackpackContainer menu, Item item) {
        int count = player.getInventory().countItem(item);
        for (Slot slot : menu.slots) if (slot.container != player.getInventory() && slot.getItem().is(item)) count += slot.getItem().getCount();
        return count;
    }

    /** Every recipe of Spore: laid out by the button of JEI, then taken by hand or with a shift click. */
    private static void craftAll(GameTestHelper helper, String name, boolean shift) {
        ServerPlayer player = player(helper, name);
        int crafted = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            List<Integer> inputs = SurgeryUpgradeContainer.inputsOf(recipe);
            if (inputs.isEmpty()) continue;
            boolean graft = recipe instanceof GraftingRecipe;
            player.getInventory().clearContent();
            player.containerMenu.setCarried(ItemStack.EMPTY);
            BackpackContainer menu = openBackpack(player);
            SurgeryUpgradeContainer table = table(helper, menu);
            int needed = 0;
            for (int input : inputs) {
                Ingredient ingredient = SurgeryUpgradeContainer.ingredient(recipe, input);
                if (ingredient.isEmpty()) continue;
                helper.assertTrue(player.getInventory().add(ingredient.getItems()[0].copyWithCount(1)), "no room for the parts");
                needed++;
            }
            if (!graft) player.getInventory().add(new ItemStack(Items.STRING));
            lay(table, holder, false);

            int laid = 0;
            for (int input : inputs) laid += table.input(input).getItem().getCount();
            helper.assertTrue(laid == needed, holder.id() + ": " + laid + " of " + needed + " parts were laid out");
            Slot result = graft ? table.graftResult() : table.surgeryResult();
            Item wanted = recipe.getResultItem(helper.getLevel().registryAccess()).getItem();
            helper.assertTrue(result.getItem().is(wanted), holder.id() + " gives " + result.getItem());

            int index = menu.getInventorySlotsSize() + menu.upgradeSlots.indexOf(result);
            helper.assertTrue(menu.getSlot(index) == result, "wrong slot number");
            menu.clicked(index, 0, shift ? ClickType.QUICK_MOVE : ClickType.PICKUP, player);
            helper.assertTrue(shift ? count(player, menu, wanted) > 0 : menu.getCarried().is(wanted), holder.id() + " was not taken");
            for (int input : inputs) helper.assertFalse(table.input(input).hasItem(), holder.id() + " did not use slot " + input);
            helper.assertFalse(table.input(SurgeryUpgradeWrapper.STITCHES).hasItem(), "the stitches were not used");
            helper.assertFalse(result.hasItem(), holder.id() + " can be taken twice");
            crafted++;
        }
        helper.assertTrue(crafted > 20, "only " + crafted + " recipes found");
        player.getInventory().clearContent();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyRecipeWorksInABackpack(GameTestHelper helper) { craftAll(helper, "surgeon", false); }

    @GameTest(template = EMPTY)
    public static void everyRecipeWorksWithAShiftClick(GameTestHelper helper) { craftAll(helper, "quick_surgeon", true); }

    @GameTest(template = EMPTY)
    public static void tableKeepsItsThingsAndNeedsStitches(GameTestHelper helper) {
        ServerPlayer player = player(helper, "tidy_surgeon");
        RecipeHolder<?> holder = helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.value() instanceof SurgeryRecipe).findFirst().orElseThrow();
        SurgeryUpgradeContainer table = table(helper, openBackpack(player));
        for (int input : SurgeryUpgradeContainer.inputsOf(holder.value())) {
            Ingredient ingredient = SurgeryUpgradeContainer.ingredient(holder.value(), input);
            if (!ingredient.isEmpty()) table.input(input).set(ingredient.getItems()[0].copyWithCount(2));
        }
        helper.assertFalse(table.surgeryResult().hasItem(), "works without stitches");
        helper.assertFalse(table.input(SurgeryUpgradeWrapper.STITCHES).mayPlace(new ItemStack(Items.DIRT)), "sews with dirt");
        table.input(SurgeryUpgradeWrapper.STITCHES).set(new ItemStack(Items.STRING));
        helper.assertTrue(table.surgeryResult().hasItem(), "no result with stitches");

        SurgeryUpgradeContainer again = table(helper, reopen(player));
        helper.assertTrue(again.input(SurgeryUpgradeWrapper.STITCHES).getItem().is(Items.STRING), "the table was empty after closing");
        helper.assertTrue(again.surgeryResult().hasItem(), "no result after opening again");
        helper.succeed();
    }

    /** Asking for a recipe over and over must neither make nor lose anything. */
    @GameTest(template = EMPTY)
    public static void layingOutKeepsTheNumberOfItems(GameTestHelper helper) {
        ServerPlayer player = player(helper, "greedy_surgeon");
        RecipeHolder<?> holder = helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.value() instanceof SurgeryRecipe).findFirst().orElseThrow();
        BackpackContainer menu = openBackpack(player);
        SurgeryUpgradeContainer table = table(helper, menu);
        List<Integer> inputs = SurgeryUpgradeContainer.inputsOf(holder.value());
        for (int input : inputs) {
            Ingredient ingredient = SurgeryUpgradeContainer.ingredient(holder.value(), input);
            if (!ingredient.isEmpty()) player.getInventory().add(ingredient.getItems()[0].copyWithCount(3));
        }
        int before = total(player, menu);
        for (int i = 0; i < 4; i++) {
            lay(table, holder, i % 2 == 0);
            helper.assertTrue(total(player, menu) == before, "there were " + before + " items and now " + total(player, menu));
        }
        player.getInventory().clearContent();
        helper.succeed();
    }

    private static int total(ServerPlayer player, BackpackContainer menu) {
        int total = 0;
        for (Slot slot : menu.slots) total += slot.getItem().getCount();
        for (int input = 0; input < SurgeryUpgradeWrapper.SLOTS; input++) {
            var table = menu.getUpgradeContainers().values().stream().filter(SurgeryUpgradeContainer.class::isInstance).findFirst().orElseThrow();
            total += ((SurgeryUpgradeContainer) table).input(input).getItem().getCount();
        }
        return total;
    }
}
