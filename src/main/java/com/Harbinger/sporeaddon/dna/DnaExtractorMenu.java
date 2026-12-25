package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.AddonMenus;
import com.Harbinger.sporeaddon.util.IntDataSlots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public class DnaExtractorMenu extends AbstractContainerMenu {
    public static final int BUTTON_TOGGLE = 0;
    private static final int VALUES = 10;

    public final DnaExtractorBlockEntity blockEntity;
    private final ContainerData data;

    public DnaExtractorMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, (DnaExtractorBlockEntity) inventory.player.level().getBlockEntity(extraData.readBlockPos()),
                new SimpleContainerData(VALUES * 2));
    }

    public DnaExtractorMenu(int id, Inventory inventory, DnaExtractorBlockEntity blockEntity, ContainerData data) {
        super(AddonMenus.DNA_EXTRACTOR_MENU.get(), id);
        this.blockEntity = blockEntity;
        this.data = data;

        addMachineSlot(DnaExtractorBlockEntity.SLOT_BIOMATERIAL, 39, 21);
        addMachineSlot(DnaExtractorBlockEntity.SLOT_LOOT, 39, 45);
        addMachineSlot(DnaExtractorBlockEntity.SLOT_DNA, 109, 33);
        addMachineSlot(DnaExtractorBlockEntity.SLOT_SLAG, 109, 67);
        for (int slot = DnaExtractorBlockEntity.SLOT_MODULES; slot < DnaExtractorBlockEntity.SLOTS; slot++) {
            addMachineSlot(slot, 33 + (slot - DnaExtractorBlockEntity.SLOT_MODULES) * 18, 71);
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 118 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 176));
        }
        addDataSlots(data);
    }

    private void addMachineSlot(int index, int x, int y) {
        addSlot(new SlotItemHandler(blockEntity.getItems(), index, x, y));
    }

    private int value(int index) { return IntDataSlots.read(data, index); }

    public int getEnergy() { return value(0); }
    public int getCapacity() { return value(1); }
    public int getProgress() { return value(2); }
    public int getCycleTicks() { return value(3); }
    public DnaExtractorBlockEntity.Status getStatus() { return DnaExtractorBlockEntity.Status.values()[value(4)]; }
    public boolean isTurnedOn() { return value(5) != 0; }
    public double getChance() { return (double) value(6) / DnaExtractorBlockEntity.PERCENT_SCALE; }
    public double getExplosionChance() { return (double) value(7) / DnaExtractorBlockEntity.PERCENT_SCALE; }
    public int getEnergyPerTick() { return value(8); }
    public boolean isPowered() { return value(9) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_TOGGLE) return false;
        blockEntity.setEnabled(!blockEntity.isEnabled());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < DnaExtractorBlockEntity.SLOTS
                ? moveItemStackTo(stack, DnaExtractorBlockEntity.SLOTS, slots.size(), true)
                : moveItemStackTo(stack, 0, DnaExtractorBlockEntity.SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(blockEntity, player);
    }
}
