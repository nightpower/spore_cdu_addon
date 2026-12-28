package com.Harbinger.sporeaddon.disinfection;

import com.Harbinger.sporeaddon.util.IntDataSlots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public class DisinfectionStationMenu extends AbstractContainerMenu {
    public static final int BUTTON_TREAT = 0;
    static final int SLOT_X = 17, SLOT_Y = 27, SLOT_STEP = 24;
    private static final int VALUES = 2;

    private final DisinfectionStationBlockEntity station;
    private final ContainerData data;

    public DisinfectionStationMenu(int id, Inventory inventory, FriendlyByteBuf extraData) {
        this(id, inventory, (DisinfectionStationBlockEntity) inventory.player.level().getBlockEntity(extraData.readBlockPos()),
                new SimpleContainerData(VALUES * 2));
    }

    public DisinfectionStationMenu(int id, Inventory inventory, DisinfectionStationBlockEntity station, ContainerData data) {
        super(DisinfectionContent.STATION_MENU.get(), id);
        this.station = station;
        this.data = data;
        for (int slot = 0; slot < DisinfectionStationBlockEntity.SLOTS; slot++) {
            addSlot(new SlotItemHandler(station.getItems(), slot, SLOT_X + slot * SLOT_STEP, SLOT_Y));
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 118 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 176));
        addDataSlots(data);
    }

    /** Treatments left of the set that is already in use. */
    public int getCharges() { return IntDataSlots.read(data, 0); }
    public int getTreatments() { return IntDataSlots.read(data, 1); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return id == BUTTON_TREAT && player instanceof ServerPlayer patient && station.treat(patient);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < DisinfectionStationBlockEntity.SLOTS
                ? moveItemStackTo(stack, DisinfectionStationBlockEntity.SLOTS, slots.size(), true)
                : moveItemStackTo(stack, 0, DisinfectionStationBlockEntity.SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) { return Container.stillValidBlockEntity(station, player); }
}
