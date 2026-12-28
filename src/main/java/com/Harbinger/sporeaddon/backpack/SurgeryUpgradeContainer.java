package com.Harbinger.sporeaddon.backpack;

import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.Spore.core.Ssounds;
import com.Harbinger.Spore.Recipes.GraftingRecipe;
import com.Harbinger.Spore.Recipes.SurgeryRecipe;
import com.Harbinger.Spore.SBlockEntities.SurgeryTableBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SlotSuppliedHandler;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/** The slots of the surgery tab. All rules come from Spore's own table. */
public class SurgeryUpgradeContainer extends UpgradeContainerBase<SurgeryUpgradeWrapper, SurgeryUpgradeContainer> {
    public static final TagKey<Item> STITCHES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("spore", "stitches"));
    private static final int OFF_SCREEN = -100;

    private final Slot[] inputs = new Slot[SurgeryUpgradeWrapper.SLOTS];
    private final ResultSlot surgeryResult = new ResultSlot(false);
    private final ResultSlot graftResult = new ResultSlot(true);
    private boolean busy;
    /** The table after a shift click that is still under way. */
    @Nullable
    private SurgeryTableBlockEntity moving;

    public SurgeryUpgradeContainer(Player player, int id, SurgeryUpgradeWrapper wrapper,
                                   UpgradeContainerType<SurgeryUpgradeWrapper, SurgeryUpgradeContainer> type) {
        super(player, id, wrapper, type);
        // Slots that take one thing only come first, so that a shift click finds them before the grid
        for (int slot = SurgeryUpgradeWrapper.STITCHES; slot < SurgeryUpgradeWrapper.GRAFT; slot++) addInput(slot);
        for (int slot = 0; slot < SurgeryUpgradeWrapper.GRID; slot++) addInput(slot);
        for (int slot = SurgeryUpgradeWrapper.GRAFT; slot < SurgeryUpgradeWrapper.SLOTS; slot++) addInput(slot);
        slots.add(surgeryResult);
        slots.add(graftResult);
    }

    private void addInput(int index) {
        Slot slot = new SlotSuppliedHandler(supplyFromWrapper(SurgeryUpgradeWrapper::getInventory), index, OFF_SCREEN, OFF_SCREEN) {
            @Override
            public boolean mayPlace(ItemStack stack) { return accepts(index, stack) && super.mayPlace(stack); }

            @Override
            public void setChanged() {
                super.setChanged();
                updateResults();
            }
        };
        inputs[index] = slot;
        slots.add(slot);
    }

    private static boolean accepts(int slot, ItemStack stack) {
        return switch (slot) {
            case SurgeryTableBlockEntity.STRING_SLOT -> stack.is(STITCHES);
            case SurgeryTableBlockEntity.AGENT_SLOT_1 -> stack.is(Sitems.HARDENING_AGENT.get());
            case SurgeryTableBlockEntity.AGENT_SLOT_2 -> stack.is(Sitems.SHARPENING_AGENT.get());
            case SurgeryTableBlockEntity.AGENT_SLOT_3 -> stack.is(Sitems.INTEGRATING_AGENT.get());
            default -> true;
        };
    }

    public Slot input(int index) { return inputs[index]; }
    public Slot surgeryResult() { return surgeryResult; }
    public Slot graftResult() { return graftResult; }

    /** Which of the input slots a recipe of Spore fills, or an empty list if it is not one for this table. */
    public static List<Integer> inputsOf(Recipe<?> recipe) {
        if (recipe instanceof SurgeryRecipe) return IntStream.range(0, SurgeryUpgradeWrapper.GRID).boxed().toList();
        if (recipe instanceof GraftingRecipe) {
            return IntStream.range(SurgeryUpgradeWrapper.GRAFT, SurgeryUpgradeWrapper.SLOTS).boxed().toList();
        }
        return List.of();
    }

    public static Ingredient ingredient(Recipe<?> recipe, int input) {
        int slot = SurgeryUpgradeWrapper.tableSlot(input);
        return slot < recipe.getIngredients().size() ? recipe.getIngredients().get(slot) : Ingredient.EMPTY;
    }

    @Override
    public void onInit() {
        super.onInit();
        updateResults();
    }

    private void updateResults() {
        Level level = player.level();
        if (level.isClientSide || busy) return;
        SurgeryTableBlockEntity table = upgradeWrapper.table(level, player.blockPosition());
        boolean stitched = !upgradeWrapper.getInventory().getStackInSlot(SurgeryUpgradeWrapper.STITCHES).isEmpty();
        surgeryResult.set(!stitched ? ItemStack.EMPTY
                : table.getCurrentRecipe().map(recipe -> recipe.value().getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY));
        graftResult.set(table.getCurrentGraftingRecipe().map(recipe -> recipe.value().getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY));
    }

    /** Finishes a result as Spore's menu does and returns the table without the things that were used. */
    private SurgeryTableBlockEntity craft(ItemStack result, boolean graft) {
        SurgeryTableBlockEntity table = upgradeWrapper.table(player.level(), player.blockPosition());
        // Grafting reads the old items before they are gone
        if (graft) {
            table.assembleGraft(result);
            table.consumeItemsGrafting();
        } else {
            table.consumeItems();
            table.assembleWeapon(player, result);
        }
        return table;
    }

    private void use(SurgeryTableBlockEntity table) {
        change(() -> upgradeWrapper.takeFrom(table));
        player.level().playSound(null, player.blockPosition(), Ssounds.SURGERY.value(), SoundSource.PLAYERS, 1, 1);
    }

    /** Several slots change, the results are worked out once. */
    private void change(Runnable action) {
        busy = true;
        try {
            action.run();
        } finally {
            busy = false;
        }
        updateResults();
    }

    /** Lays out a recipe with things from the backpack and the player, once or as often as they last. */
    void fill(Player player, Recipe<?> recipe, boolean asManyAsPossible) {
        List<Integer> targets = inputsOf(recipe);
        if (targets.isEmpty()) return;
        change(() -> {
            var inventory = upgradeWrapper.getInventory();
            for (int slot : targets) {
                ItemStack old = inventory.getStackInSlot(slot);
                if (old.isEmpty()) continue;
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
                upgradeWrapper.putBack(player, old.copy());
            }
            int rounds = 0;
            while (rounds < (asManyAsPossible ? 64 : 1) && fillOnce(player, recipe, targets)) rounds++;
            if (recipe instanceof SurgeryRecipe) {
                for (int i = inventory.getStackInSlot(SurgeryUpgradeWrapper.STITCHES).getCount(); i < rounds; i++) {
                    if (!add(player, SurgeryUpgradeWrapper.STITCHES, Ingredient.of(STITCHES))) break;
                }
            }
        });
    }

    private boolean fillOnce(Player player, Recipe<?> recipe, List<Integer> targets) {
        var inventory = upgradeWrapper.getInventory();
        for (int i = 0; i < targets.size(); i++) {
            Ingredient ingredient = ingredient(recipe, targets.get(i));
            if (ingredient.isEmpty() || add(player, targets.get(i), ingredient)) continue;
            // Not enough for a whole round
            for (int j = 0; j < i; j++) {
                if (ingredient(recipe, targets.get(j)).isEmpty()) continue;
                upgradeWrapper.putBack(player, inventory.extractItem(targets.get(j), 1, false));
            }
            return false;
        }
        return true;
    }

    private boolean add(Player player, int slot, Ingredient ingredient) {
        var inventory = upgradeWrapper.getInventory();
        ItemStack present = inventory.getStackInSlot(slot);
        if (present.getCount() >= present.getMaxStackSize() && !present.isEmpty()) return false;
        ItemStack taken = upgradeWrapper.takeOne(player, stack -> ingredient.test(stack) && inventory.isItemValid(slot, stack)
                && (present.isEmpty() || ItemStack.isSameItemSameComponents(present, stack)));
        if (taken.isEmpty()) return false;
        inventory.setStackInSlot(slot, taken.copyWithCount(present.getCount() + 1));
        return true;
    }

    /** With a shift click the agents have to work before the item moves. Nothing is used until it has moved. */
    @Override
    public ItemStack getSlotStackToTransfer(Slot slot) {
        if (!(slot instanceof ResultSlot result)) return super.getSlotStackToTransfer(slot);
        ItemStack stack = slot.getItem().copy();
        if (!player.level().isClientSide && !stack.isEmpty()) moving = craft(stack, result.graft);
        return stack;
    }

    @Override
    public void onTakeFromSlot(Slot slot, Player player, ItemStack stack) {
        if (!(slot instanceof ResultSlot)) {
            super.onTakeFromSlot(slot, player, stack);
        } else if (moving != null) {
            SurgeryTableBlockEntity table = moving;
            moving = null;
            use(table);
        }
    }

    @Override
    public boolean allowsPickupAll(Slot slot) { return !(slot instanceof ResultSlot); }

    /** Client side: asks the server to lay out a recipe, see {@link #fill}. */
    public void requestFill(ResourceLocation recipe, boolean asManyAsPossible) {
        sendDataToServer(() -> {
            CompoundTag data = new CompoundTag();
            data.putString("recipe", recipe.toString());
            data.putBoolean("max", asManyAsPossible);
            return data;
        });
    }

    @Override
    public void handlePacket(CompoundTag data) {
        ResourceLocation id = ResourceLocation.tryParse(data.getString("recipe"));
        if (id == null || player.level().isClientSide) return;
        player.level().getRecipeManager().byKey(id).ifPresent(recipe -> fill(player, recipe.value(), data.getBoolean("max")));
    }

    private class ResultSlot extends Slot {
        private final boolean graft;

        ResultSlot(boolean graft) {
            super(new SimpleContainer(1), 0, OFF_SCREEN, OFF_SCREEN);
            this.graft = graft;
        }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            if (!player.level().isClientSide && !stack.isEmpty()) use(craft(stack, graft));
        }
    }
}
