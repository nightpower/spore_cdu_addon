package com.Harbinger.sporeaddon.disinfection;

import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.util.IntDataSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

public class DisinfectionStationBlockEntity extends BlockEntity {
    public static final int SLOT_APPLE = 0, SLOT_REAGENT = 1, SLOT_ICE = 2, SLOTS = 3;

    private int charges;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { changed(); }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return switch (slot) {
                case SLOT_APPLE -> stack.is(Items.GOLDEN_APPLE);
                case SLOT_REAGENT -> stack.is(Sitems.SYMBIOTIC_REAGENT.get());
                default -> stack.is(Sitems.ICE_CANISTER.get());
            };
        }
    };

    /** Pipes and hoppers may only bring supplies. */
    private final IItemHandler supplies = new IItemHandler() {
        @Override
        public int getSlots() { return SLOTS; }
        @Override
        public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return items.insertItem(slot, stack, simulate); }
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override
        public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }
    };

    public final ContainerData dataAccess = new IntDataSlots(() -> charges, this::treatments);

    public DisinfectionStationBlockEntity(BlockPos pos, BlockState state) {
        super(DisinfectionContent.STATION_BE.get(), pos, state);
    }

    public ItemStackHandler getItems() { return items; }
    public IItemHandler getSupplies() { return supplies; }

    /** Treatments left, with those that are still in the slots. */
    public int treatments() {
        int sets = Integer.MAX_VALUE;
        for (int slot = 0; slot < SLOTS; slot++) sets = Math.min(sets, items.getStackInSlot(slot).getCount());
        return charges + sets * DisinfectionContent.treatmentsPerSet();
    }

    /** Removes overload from the player for one charge. Nothing is used when there is nothing to remove. */
    public boolean treat(ServerPlayer player) {
        SymbiosisData data = Symbiosis.get(player);
        if (data.overload() <= 0) return refuse(player, "message.sporeaddon.disinfector.not_needed");
        if (treatments() <= 0) return refuse(player, "message.sporeaddon.disinfection_station.empty");
        if (charges <= 0) {
            charges = DisinfectionContent.treatmentsPerSet();
            for (int slot = 0; slot < SLOTS; slot++) items.extractItem(slot, 1, false);
        }
        charges--;
        changed();

        SymbiosisData after = data.withOverload(data.overload() - AddonConfig.DISINFECTOR_POWER.get().floatValue());
        Symbiosis.set(player, after);
        player.serverLevel().playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1.4F);
        player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY(0.5), player.getZ(), 25, 0.4, 0.6, 0.4, 0.02);
        player.displayClientMessage(Component.translatable("message.sporeaddon.disinfector.used", Math.round(after.overload())), true);
        return true;
    }

    private static boolean refuse(ServerPlayer player, String message) {
        player.displayClientMessage(Component.translatable(message), true);
        return false;
    }

    private void changed() {
        setChanged();
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        boolean ready = treatments() > 0;
        if (state.hasProperty(DisinfectionStationBlock.LIT) && state.getValue(DisinfectionStationBlock.LIT) != ready) {
            level.setBlockAndUpdate(worldPosition, state.setValue(DisinfectionStationBlock.LIT, ready));
        }
    }

    /** For a block that is being removed, so the block itself is not touched. */
    List<ItemStack> contents() {
        List<ItemStack> contents = new ArrayList<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) contents.add(items.getStackInSlot(slot).copy());
        }
        return contents;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Charges", charges);
        tag.put("Inventory", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        charges = tag.getInt("Charges");
        if (tag.contains("Inventory")) items.deserializeNBT(registries, tag.getCompound("Inventory"));
    }
}
