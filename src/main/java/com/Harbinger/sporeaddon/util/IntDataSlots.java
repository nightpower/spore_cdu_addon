package com.Harbinger.sporeaddon.util;

import net.minecraft.world.inventory.ContainerData;

import java.util.function.IntSupplier;

/**
 * Menu data slots travel as 16-bit numbers, so values above 32767 (for example 100000 FE) arrive broken.
 * This splits every int into two slots; {@link #read} joins them again on the client.
 */
public final class IntDataSlots implements ContainerData {
    private final IntSupplier[] values;

    public IntDataSlots(IntSupplier... values) {
        this.values = values;
    }

    public static int read(ContainerData data, int index) {
        return (data.get(index * 2) & 0xFFFF) | (data.get(index * 2 + 1) << 16);
    }

    @Override
    public int get(int slot) {
        int value = values[slot / 2].getAsInt();
        return slot % 2 == 0 ? value & 0xFFFF : value >>> 16;
    }

    @Override
    public void set(int slot, int value) {}

    @Override
    public int getCount() {
        return values.length * 2;
    }
}
