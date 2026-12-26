package com.Harbinger.sporeaddon.industry.reactor;

import com.Harbinger.sporeaddon.industry.InfectedCall;
import com.Harbinger.sporeaddon.industry.reactor.FleshEngineBlock.Mood;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/** Needs no fuel but meat. Hungry it turns at half speed and calls infected, starved it falls asleep. A new one sleeps until its first meal. */
public class FleshEngineBlockEntity extends GeneratingKineticBlockEntity {
    private static final int SECOND = 20, SCREAM_SECONDS = 30, SYNC_SECONDS = 5;

    /** Seconds it is still fed, and seconds it has been hungry since. */
    private int satiety, hunger;
    private final IItemHandler items = new Mouth();

    public FleshEngineBlockEntity(BlockPos pos, BlockState state) { this(ReactorContent.FLESH_ENGINE_BE.get(), pos, state); }

    public FleshEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public Mood mood() { return getBlockState().getOptionalValue(FleshEngineBlock.MOOD).orElse(Mood.DORMANT); }

    public int satiety() { return satiety; }

    public IItemHandler items() { return items; }

    /** Eats only what fits, so that nothing is wasted. Returns how many pieces. */
    public int feed(int count, boolean simulate) {
        int meal = ReactorConfig.ENGINE_SECONDS_PER_MEAL.get();
        int room = ReactorConfig.ENGINE_STOMACH.get() - satiety;
        // A stomach smaller than one meal still takes one when empty
        int eaten = satiety == 0 ? Math.min(count, Math.max(1, room / meal)) : Math.min(count, room / meal);
        if (eaten <= 0 || simulate) return Math.max(0, eaten);
        int signal = signal();
        satiety += eaten * meal;
        hunger = 0;
        if (level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 0.7F, 0.7F);
            setMood(Mood.FED);
            if (signal != signal()) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        setChanged();
        sendData();
        return eaten;
    }

    public int signal() { return satiety <= 0 ? 0 : 1 + Math.min(14, Mth.floor(14F * satiety / ReactorConfig.ENGINE_STOMACH.get())); }

    @Override
    public void initialize() {
        super.initialize();
        if (!hasSource() || getGeneratedSpeed() > getTheoreticalSpeed()) updateGeneratedRotation();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || server.getGameTime() % SECOND != Math.floorMod(worldPosition.hashCode(), SECOND)) return;
        second(server);
    }

    private void second(ServerLevel level) {
        switch (mood()) {
            case FED -> {
                int signal = signal();
                satiety = Math.max(0, satiety - 1);
                level.playSound(null, worldPosition, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 0.35F, 0.9F);
                if (signal != signal()) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                if (satiety == 0) setMood(Mood.HUNGRY);
                if (satiety % SYNC_SECONDS == 0) sendData();
                setChanged();
            }
            case HUNGRY -> {
                if (hunger++ % SCREAM_SECONDS == 0) scream(level);
                if (hunger >= ReactorConfig.ENGINE_STARVE_SECONDS.get()) starve(level);
                setChanged();
            }
            case DORMANT -> {}
        }
    }

    private void scream(ServerLevel level) {
        level.playSound(null, worldPosition, SoundEvents.RAVAGER_ROAR, SoundSource.BLOCKS, 2, 1.6F);
        if (ReactorConfig.ENGINE_CALL_RADIUS.get() > 0 && Outbreak.isPossible(level, worldPosition)) {
            InfectedCall.attract(level, worldPosition, ReactorConfig.ENGINE_CALL_RADIUS.get());
        }
    }

    private void starve(ServerLevel level) {
        if (ReactorConfig.ENGINE_WORM.get()) Outbreak.worm(level, worldPosition);
        hunger = 0;
        setMood(Mood.DORMANT);
    }

    private void setMood(Mood mood) {
        if (mood() == mood) return;
        level.setBlock(worldPosition, getBlockState().setValue(FleshEngineBlock.MOOD, mood), Block.UPDATE_ALL);
        updateGeneratedRotation();
        setChanged();
    }

    @Override
    public float getGeneratedSpeed() {
        float speed = switch (mood()) {
            case FED -> ReactorConfig.ENGINE_SPEED.get();
            case HUNGRY -> ReactorConfig.ENGINE_SPEED.get() / 2F;
            case DORMANT -> 0;
        };
        return getBlockState().hasProperty(FleshEngineBlock.FACING) ? convertToDirection(speed, getBlockState().getValue(FleshEngineBlock.FACING)) : 0;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = mood() == Mood.DORMANT ? 0 : (float) ReactorConfig.ENGINE_STRESS.get() / ReactorConfig.ENGINE_SPEED.get();
        return lastCapacityProvided;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Satiety", satiety);
        tag.putInt("Hunger", hunger);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        satiety = tag.getInt("Satiety");
        hunger = tag.getInt("Hunger");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        Mood mood = mood();
        Goggles.line(tooltip, getBlockState().getBlock().getName(), ChatFormatting.WHITE);
        Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.flesh_engine." + mood.getSerializedName()),
                mood == Mood.FED ? ChatFormatting.GREEN : mood == Mood.HUNGRY ? ChatFormatting.RED : ChatFormatting.GRAY);
        Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.flesh_engine.satiety",
                Math.min(100, Math.round(100F * satiety / ReactorConfig.ENGINE_STOMACH.get())), Mth.positiveCeilDiv(satiety, 60)), ChatFormatting.GRAY);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    private final class Mouth implements IItemHandler {
        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            return stack.copyWithCount(stack.getCount() - feed(stack.getCount(), simulate));
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return stack.is(ReactorContent.ENGINE_FOOD); }
    }
}
