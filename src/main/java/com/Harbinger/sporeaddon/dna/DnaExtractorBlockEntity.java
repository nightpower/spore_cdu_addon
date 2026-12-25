package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.AddonBlockEntities;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.util.IntDataSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class DnaExtractorBlockEntity extends BlockEntity {
    public static final int SLOT_BIOMATERIAL = 0;
    public static final int SLOT_LOOT = 1;
    public static final int SLOT_DNA = 2;
    public static final int SLOT_SLAG = 3;
    /** First of the module slots, one per {@link ExtractorModuleItem.Type} in the order of the enum. */
    public static final int SLOT_MODULES = 4;
    public static final int SLOTS = SLOT_MODULES + ExtractorModuleItem.Type.values().length;

    /** Percentages travel to the client as whole numbers of this many parts per percent. */
    public static final int PERCENT_SCALE = 10_000;
    private static final int TICKS_UNTIL_UNLIT = 10;

    public enum Status { WORKING, TURNED_OFF, REDSTONE, NO_INPUT, OUTPUT_FULL, NO_ENERGY }

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return switch (slot) {
                case SLOT_BIOMATERIAL -> DnaTags.isBiomaterial(stack);
                case SLOT_LOOT -> DnaTags.branchOf(stack) != null;
                case SLOT_DNA, SLOT_SLAG -> false;
                default -> stack.getItem() instanceof ExtractorModuleItem module && module.type == moduleType(slot);
            };
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < SLOT_MODULES ? super.getSlotLimit(slot) : moduleType(slot).limit();
        }
    };

    /** What pipes and hoppers see: they fill the inputs and empty the outputs, modules are left alone. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() { return SLOT_MODULES; }
        @Override
        public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return items.insertItem(slot, stack, simulate); }
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == SLOT_DNA || slot == SLOT_SLAG ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
        @Override
        public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }
    };

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int room = getMaxEnergyStored() - energy;
            int received = Math.max(0, Math.min(room, Math.min(amount, AddonConfig.EXTRACTOR_MAX_RECEIVE.get())));
            if (!simulate && received > 0) {
                energy += received;
                setChanged();
            }
            return received;
        }
        @Override
        public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override
        public int getEnergyStored() { return energy; }
        @Override
        public int getMaxEnergyStored() { return AddonConfig.EXTRACTOR_CAPACITY.get(); }
        @Override
        public boolean canExtract() { return false; }
        @Override
        public boolean canReceive() { return true; }
    };

    private int energy;
    private int progress;
    private boolean enabled = true;
    private int idleTicks;

    public final ContainerData dataAccess = new IntDataSlots(
            () -> energy,
            energyStorage::getMaxEnergyStored,
            () -> progress,
            this::cycleTicks,
            () -> status().ordinal(),
            () -> enabled ? 1 : 0,
            () -> (int) Math.round(dnaChance() * PERCENT_SCALE),
            () -> (int) Math.round(AddonConfig.EXPLOSION_CHANCE.get() * PERCENT_SCALE),
            this::energyPerTick,
            () -> isPowered() ? 1 : 0);

    public DnaExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(AddonBlockEntities.DNA_EXTRACTOR_BE.get(), pos, state);
    }

    private static ExtractorModuleItem.Type moduleType(int slot) {
        return ExtractorModuleItem.Type.values()[slot - SLOT_MODULES];
    }

    public static String formatPercent(double percent) {
        return new BigDecimal(percent).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public ItemStackHandler getItems() { return items; }
    public IItemHandler getAutomationHandler() { return automation; }
    public IEnergyStorage getEnergyStorage() { return energyStorage; }
    public int getProgress() { return progress; }
    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        enabled = value;
        setChanged();
    }

    /** Working modules of a type. The limit is checked here too, in case the config was lowered afterwards. */
    public int moduleCount(ExtractorModuleItem.Type type) {
        return Math.min(type.limit(), items.getStackInSlot(SLOT_MODULES + type.ordinal()).getCount());
    }

    public int energyPerTick() {
        double saving = AddonConfig.OPTIMIZER_ENERGY_SAVING.get() / 100;
        return (int) Math.round(AddonConfig.EXTRACTOR_ENERGY_PER_TICK.get()
                * Math.pow(1 - saving, moduleCount(ExtractorModuleItem.Type.ENERGY_OPTIMIZER)));
    }

    public int cycleTicks() {
        double penalty = AddonConfig.OPTIMIZER_TIME_PENALTY.get() / 100;
        return (int) Math.round(AddonConfig.EXTRACTOR_CYCLE_TICKS.get()
                * Math.pow(1 + penalty, moduleCount(ExtractorModuleItem.Type.ENERGY_OPTIMIZER)));
    }

    /** Chance in percent for the biomaterial that is inside now. An empty slot counts as common. */
    public double dnaChance() {
        double base = DnaTags.isRare(items.getStackInSlot(SLOT_BIOMATERIAL))
                ? AddonConfig.RARE_CHANCE.get() : AddonConfig.COMMON_CHANCE.get();
        return Math.min(100, base
                + moduleCount(ExtractorModuleItem.Type.NETHER_CATALYST) * AddonConfig.CATALYST_BONUS.get()
                + moduleCount(ExtractorModuleItem.Type.RESONANCE) * AddonConfig.RESONANCE_BONUS.get());
    }

    private boolean isPowered() {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    public Status status() {
        if (!enabled) return Status.TURNED_OFF;
        if (isPowered()) return Status.REDSTONE;
        DnaBranch branch = DnaTags.branchOf(items.getStackInSlot(SLOT_LOOT));
        if (branch == null || !DnaTags.isBiomaterial(items.getStackInSlot(SLOT_BIOMATERIAL))) return Status.NO_INPUT;
        // The result is not known in advance, so there has to be room for either
        if (!fits(SLOT_DNA, dnaResult(branch)) || !fits(SLOT_SLAG, new ItemStack(AddonItems.BIO_SLAG.get()))) return Status.OUTPUT_FULL;
        return energy < energyPerTick() ? Status.NO_ENERGY : Status.WORKING;
    }

    private static ItemStack dnaResult(DnaBranch branch) {
        return new ItemStack(DnaItem.of(branch), AddonConfig.DNA_PER_EXTRACTION.get());
    }

    private boolean fits(int slot, ItemStack result) {
        ItemStack present = items.getStackInSlot(slot);
        return present.isEmpty() || ItemStack.isSameItemSameComponents(present, result)
                && present.getCount() + result.getCount() <= present.getMaxStackSize();
    }

    private void output(int slot, ItemStack result) {
        ItemStack present = items.getStackInSlot(slot);
        items.setStackInSlot(slot, present.isEmpty() ? result : present.copyWithCount(present.getCount() + result.getCount()));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DnaExtractorBlockEntity be) {
        Status status = be.status();
        if (status != Status.WORKING) {
            // Without ingredients the cycle is lost, anything else only pauses it
            if (status == Status.NO_INPUT) be.progress = 0;
            // A weak power source starves the machine every other tick, that should not make it flicker
            if (state.getValue(DnaExtractorBlock.LIT) && ++be.idleTicks >= TICKS_UNTIL_UNLIT) {
                level.setBlock(pos, state.setValue(DnaExtractorBlock.LIT, false), Block.UPDATE_ALL);
            }
            return;
        }
        be.idleTicks = 0;
        if (!state.getValue(DnaExtractorBlock.LIT)) {
            level.setBlock(pos, state.setValue(DnaExtractorBlock.LIT, true), Block.UPDATE_ALL);
        }
        be.energy -= be.energyPerTick();
        be.progress++;
        be.setChanged();
        if (be.progress >= be.cycleTicks()) {
            be.finishCycle(level.random.nextDouble() * 100, level.random.nextDouble() * 100);
        }
    }

    /**
     * Uses up the ingredients and decides what comes out. Both rolls are 0 (inclusive) to 100 (exclusive)
     * and succeed when they are below the chance. An explosion leaves no result.
     */
    public void finishCycle(double explosionRoll, double dnaRoll) {
        DnaBranch branch = DnaTags.branchOf(items.getStackInSlot(SLOT_LOOT));
        if (branch == null) return;
        boolean success = dnaRoll < dnaChance();
        progress = 0;
        items.extractItem(SLOT_BIOMATERIAL, 1, false);
        items.extractItem(SLOT_LOOT, 1, false);

        if (explosionRoll < AddonConfig.EXPLOSION_CHANCE.get()) {
            explode();
        } else if (success) {
            output(SLOT_DNA, dnaResult(branch));
        } else {
            output(SLOT_SLAG, new ItemStack(AddonItems.BIO_SLAG.get()));
        }
    }

    private void explode() {
        Level level = this.level;
        if (level == null) return;
        BlockPos pos = worldPosition;
        // Taken out first and dropped last, so that the blast does not destroy them
        List<ItemStack> drops = takeContents();
        if (AddonConfig.EXPLOSION_DROPS_MACHINE.get()) drops.add(new ItemStack(AddonItems.DNA_EXTRACTOR.get()));

        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                AddonConfig.EXPLOSION_POWER.get().floatValue(),
                AddonConfig.EXPLOSION_BREAKS_BLOCKS.get() ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        level.setBlock(pos, AddonBlocks.FUNGAL_SPROUT.get().defaultBlockState(), Block.UPDATE_ALL);
        drops.forEach(stack -> Block.popResource(level, pos, stack));
    }

    /** Empties the machine. */
    List<ItemStack> takeContents() {
        List<ItemStack> contents = new ArrayList<>();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) contents.add(stack);
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
        return contents;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy);
        tag.putInt("Progress", progress);
        tag.putBoolean("Enabled", enabled);
        tag.put("Inventory", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = tag.getInt("Energy");
        progress = tag.getInt("Progress");
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        if (tag.contains("Inventory")) items.deserializeNBT(registries, tag.getCompound("Inventory"));
    }
}
