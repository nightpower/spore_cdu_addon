package com.Harbinger.sporeaddon.backpack;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.SBlockEntities.SurgeryTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.inventory.StatefulComponentItemHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeWrapperBase;
import net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** What lies on the table. It stays in the upgrade when the backpack is closed. */
public class SurgeryUpgradeWrapper extends UpgradeWrapperBase<SurgeryUpgradeWrapper, SurgeryUpgradeItem> {
    /** The grid, then the stitches and three agents, as on Spore's table. */
    public static final int GRID = 16;
    public static final int STITCHES = SurgeryTableBlockEntity.STRING_SLOT;
    /** The three grafting slots. Spore's table keeps its first result in between. */
    public static final int GRAFT = SurgeryTableBlockEntity.OUTPUT_SLOT;
    public static final int SLOTS = GRAFT + 3;

    private final StatefulComponentItemHandler inventory;

    public SurgeryUpgradeWrapper(IStorageWrapper storage, ItemStack upgrade, Consumer<ItemStack> saveHandler) {
        super(storage, upgrade, saveHandler);
        inventory = new StatefulComponentItemHandler(upgrade, ModCoreDataComponents.LENIENT_CONTAINER.get(), SLOTS) {
            @Override
            protected void onContentsChanged(int slot, ItemStack before, ItemStack after) {
                super.onContentsChanged(slot, before, after);
                save();
            }
        };
    }

    public StatefulComponentItemHandler getInventory() { return inventory; }

    @Override
    public boolean canBeDisabled() { return false; }

    static int tableSlot(int slot) { return slot < GRAFT ? slot : slot - GRAFT + SurgeryTableBlockEntity.GRATING_ITEM_ONE; }

    /** A table of Spore with the same things on it. It is never placed, it only knows the rules. */
    SurgeryTableBlockEntity table(Level level, BlockPos pos) {
        SurgeryTableBlockEntity table = new SurgeryTableBlockEntity(pos, Sblocks.SURGERY_TABLE.get().defaultBlockState());
        table.setLevel(level);
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            // Spore compares with ItemStack.EMPTY itself
            if (!stack.isEmpty()) table.itemHandler.setStackInSlot(tableSlot(slot), stack.copy());
        }
        return table;
    }

    void takeFrom(SurgeryTableBlockEntity table) {
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = table.itemHandler.getStackInSlot(tableSlot(slot));
            inventory.setStackInSlot(slot, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
    }

    /** One item from the backpack or else from the player. */
    ItemStack takeOne(Player player, Predicate<ItemStack> wanted) {
        ItemStack found = InventoryHelper.extractFromInventory(wanted, 1, storageWrapper.getInventoryHandler(), false);
        if (!found.isEmpty()) return found;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && wanted.test(stack)) return stack.split(1);
        }
        return ItemStack.EMPTY;
    }

    void putBack(Player player, ItemStack stack) {
        ItemStack rest = InventoryHelper.insertIntoInventory(stack, storageWrapper.getInventoryHandler(), false);
        if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
    }
}
