package com.Harbinger.sporeaddon.industry.living;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** Holds one stack that is on its way. */
public class TendonBlockEntity extends BlockEntity {
    private ItemStack carried = ItemStack.EMPTY;
    private int wait;
    /** Once a row led into this piece, it is a middle piece for good, also while there is a gap before it. */
    private boolean inner;

    public TendonBlockEntity(BlockPos pos, BlockState state) { super(LivingContent.TENDON_BE.get(), pos, state); }

    public ItemStack carried() { return carried; }

    ItemStack takeAll() {
        ItemStack stack = carried;
        carried = ItemStack.EMPTY;
        return stack;
    }

    static void tick(Level level, BlockPos pos, BlockState state, TendonBlockEntity tendon) {
        if (tendon.wait > 0) {
            tendon.wait--;
            return;
        }
        Direction facing = state.getValue(TendonBlock.FACING);
        if (tendon.carried.isEmpty()) {
            // A piece in the middle of a row must not suck on whatever happens to stand behind it
            if (!tendon.inner && TendonBlock.isFed(level, pos)) {
                tendon.inner = true;
                tendon.setChanged();
            }
            if (!tendon.inner) tendon.pull(level, pos, facing);
            if (tendon.carried.isEmpty()) tendon.wait = LivingConfig.TENDON_TICKS.get();
        } else {
            tendon.push(level, pos, facing);
        }
        tendon.updateState();
    }

    private void pull(Level level, BlockPos pos, Direction facing) {
        BlockPos behind = pos.relative(facing.getOpposite());
        if (!level.isLoaded(behind) || level.getBlockEntity(behind) instanceof TendonBlockEntity) return;
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, behind, facing);
        if (source == null) return;
        for (int slot = 0; slot < source.getSlots(); slot++) {
            ItemStack taken = source.extractItem(slot, LivingConfig.TENDON_BATCH.get(), false);
            if (!taken.isEmpty()) {
                hold(taken);
                return;
            }
        }
    }

    private void push(Level level, BlockPos pos, Direction facing) {
        BlockPos front = pos.relative(facing);
        IItemHandler target = level.isLoaded(front) ? level.getCapability(Capabilities.ItemHandler.BLOCK, front, facing.getOpposite()) : null;
        if (target != null) {
            ItemStack rest = ItemHandlerHelper.insertItem(target, carried.copy(), false);
            if (rest.getCount() != carried.getCount()) {
                carried = rest;
                setChanged();
            }
        }
        if (!carried.isEmpty()) wait = LivingConfig.TENDON_TICKS.get();
    }

    private void hold(ItemStack stack) {
        carried = stack;
        wait = LivingConfig.TENDON_TICKS.get();
        setChanged();
    }

    private void updateState() {
        BlockState state = getBlockState();
        boolean full = !carried.isEmpty();
        if (level != null && state.getValue(TendonBlock.FULL) != full) level.setBlock(worldPosition, state.setValue(TendonBlock.FULL, full), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!carried.isEmpty()) tag.put("Carried", carried.save(registries));
        tag.putInt("Wait", wait);
        tag.putBoolean("Inner", inner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        carried = ItemStack.parseOptional(registries, tag.getCompound("Carried"));
        wait = tag.getInt("Wait");
        inner = tag.getBoolean("Inner");
    }

    /** Other machines may put items in through any side but the front, and take nothing out. */
    @Nullable
    IItemHandler handler(@Nullable Direction side) {
        return side == getBlockState().getValue(TendonBlock.FACING) ? null : input;
    }

    private final IItemHandler input = new IItemHandler() {
        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return carried; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !carried.isEmpty()) return stack;
            int count = Math.min(stack.getCount(), Math.min(getSlotLimit(slot), stack.getMaxStackSize()));
            if (!simulate) {
                hold(stack.copyWithCount(count));
                updateState();
            }
            return stack.copyWithCount(stack.getCount() - count);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return LivingConfig.TENDON_BATCH.get(); }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return true; }
    };
}
