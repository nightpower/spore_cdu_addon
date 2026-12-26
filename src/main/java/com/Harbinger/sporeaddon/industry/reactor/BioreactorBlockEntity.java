package com.Harbinger.sporeaddon.industry.reactor;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Sfluids;
import com.Harbinger.Spore.core.Sitems;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Digests biomass with the bile of the tank above it, for rotation or, with a redstone signal, for fuel.
 * Never refuses food: with more mass than the tank can hold it bursts.
 */
public class BioreactorBlockEntity extends GeneratingKineticBlockEntity {
    private static final int SECOND = 20, NO_TANK = 0, UNKNOWN = -1, MAX_MASS = 1_000_000_000, FUEL_LIMIT = 64;

    public enum Status { WORKING, MAKING_FUEL, NO_TANK, NO_BILE, NO_MASS, FUEL_FULL }

    private int mass, limit, tanks, fuelProgress, overfed;
    private ItemStack fuel = ItemStack.EMPTY;
    private Status status = Status.NO_TANK;
    private final IItemHandler items = new Items();

    public BioreactorBlockEntity(BlockPos pos, BlockState state) { this(ReactorContent.BIOREACTOR_BE.get(), pos, state); }

    public BioreactorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    public static int massOf(ItemStack stack) {
        if (!stack.is(ReactorContent.REACTOR_FOOD)) return 0;
        if (stack.is(Sitems.BIOMASS.get())) return 100;
        return stack.getItem() instanceof BlockItem ? 400 : 50;
    }

    public int mass() { return mass; }

    public int limit() { return limit; }

    public Status status() { return status; }

    public ItemStack fuel() { return fuel; }

    public IItemHandler items() { return items; }

    /** Takes food in, always all of it. */
    public void swallow(ItemStack food, int count) {
        mass = (int) Math.min(MAX_MASS, mass + (long) massOf(food) * count);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 0.6F, 0.6F);
        changed();
    }

    public ItemStack takeFuel(int count, boolean simulate) {
        ItemStack taken = fuel.copyWithCount(Math.min(count, fuel.getCount()));
        if (!simulate && !taken.isEmpty()) {
            fuel = fuel.copyWithCount(fuel.getCount() - taken.getCount());
            changed();
        }
        return taken;
    }

    /** 1 to 14 for a filling reactor, 15 for one about to burst. */
    public int signal() {
        if (mass <= 0) return 0;
        return mass > limit ? 15 : 1 + Mth.floor(13F * mass / Math.max(1, limit));
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!hasSource() || getGeneratedSpeed() > getTheoreticalSpeed()) updateGeneratedRotation();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || server.getGameTime() % SECOND != Math.floorMod(worldPosition.hashCode(), SECOND)) return;
        int size = findTank();
        // The rest of a big tank may be in a chunk that is not loaded yet
        if (size == UNKNOWN) return;
        int signal = signal();
        int oldTanks = tanks;
        Status old = status;
        tanks = size;
        limit = Math.max(1, size) * ReactorConfig.REACTOR_MASS_PER_TANK.get();
        status = digest(server.hasNeighborSignal(worldPosition));
        if (old != status || oldTanks != tanks) updateGeneratedRotation();
        // Create breaks a generator that something turns the other way
        if (level.getBlockEntity(worldPosition) != this) return;

        boolean active = isRunning(status);
        if (active && server.random.nextInt(3) == 0) {
            server.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.4F, 0.5F);
        }
        if (getBlockState().getValue(BioreactorBlock.ACTIVE) != active) {
            server.setBlock(worldPosition, getBlockState().setValue(BioreactorBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
        watchPressure(server);
        if (signal != signal()) server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        if (active || old != status || oldTanks != tanks) changed();
    }

    private static boolean isRunning(Status status) { return status == Status.WORKING || status == Status.MAKING_FUEL; }

    private FluidTankBlockEntity tank() {
        return level.getBlockEntity(worldPosition.above()) instanceof FluidTankBlockEntity part ? part.getControllerBE() : null;
    }

    private int findTank() {
        if (!(level.getBlockEntity(worldPosition.above()) instanceof FluidTankBlockEntity part)) return NO_TANK;
        FluidTankBlockEntity controller = part.getControllerBE();
        return controller == null ? UNKNOWN : controller.getTotalTankSize();
    }

    private Status digest(boolean powered) {
        if (tanks == NO_TANK) return Status.NO_TANK;
        if (mass <= 0) return Status.NO_MASS;
        int amount = Mth.ceil(ReactorConfig.REACTOR_DIGESTION.get() * Math.sqrt(Math.min(tanks, ReactorConfig.REACTOR_MAX_TANKS.get())));
        FluidTank tank = tank().getTankInventory();
        FluidStack bile = tank.getFluid();
        if (!bile.is(Sfluids.BILE_FLUID_SOURCE.get()) || bile.getAmount() < amount) return Status.NO_BILE;
        if (powered && fuel.getCount() >= FUEL_LIMIT) return Status.FUEL_FULL;

        tank.drain(amount, FluidAction.EXECUTE);
        int eaten = Math.min(amount, mass);
        mass -= eaten;
        if (!powered) return Status.WORKING;
        fuelProgress += eaten;
        int made = Math.min(FUEL_LIMIT - fuel.getCount(), fuelProgress / ReactorConfig.REACTOR_FUEL_MASS.get());
        if (made > 0) {
            fuelProgress -= made * ReactorConfig.REACTOR_FUEL_MASS.get();
            fuel = new ItemStack(ReactorContent.BIO_FUEL.get(), fuel.getCount() + made);
        }
        return Status.MAKING_FUEL;
    }

    private void watchPressure(ServerLevel level) {
        if (mass <= limit) {
            overfed = 0;
            return;
        }
        overfed++;
        level.playSound(null, worldPosition, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 2, 0.6F + 0.1F * Math.min(8, overfed));
        flesh(level, 12);
        if (overfed > ReactorConfig.REACTOR_WARNING.get()) burst(level);
    }

    /** Only the reactor's own content is lost, the machines stay whole. */
    private void burst(ServerLevel level) {
        mass = 0;
        overfed = 0;
        flesh(level, 120);
        level.playSound(null, worldPosition, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 3, 0.4F);
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 0.6F);
        if (ReactorConfig.REACTOR_NEST.get()) Outbreak.nest(level, worldPosition);
        changed();
    }

    private void flesh(ServerLevel level, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, count, 0.6, 0.5, 0.6, 0.1);
    }

    private void changed() {
        setChanged();
        sendData();
    }

    @Override
    public float getGeneratedSpeed() { return status == Status.WORKING ? ReactorConfig.REACTOR_SPEED.get() : 0; }

    @Override
    public float calculateAddedStressCapacity() {
        int working = Math.min(tanks, ReactorConfig.REACTOR_MAX_TANKS.get());
        lastCapacityProvided = status == Status.WORKING ? (float) ReactorConfig.REACTOR_STRESS_PER_TANK.get() * working / ReactorConfig.REACTOR_SPEED.get() : 0;
        return lastCapacityProvided;
    }

    @Override
    public void destroy() {
        super.destroy();
        if (!fuel.isEmpty()) Block.popResource(level, worldPosition, fuel);
        fuel = ItemStack.EMPTY;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Mass", mass);
        tag.putInt("Limit", limit);
        tag.putInt("Tanks", tanks);
        tag.putInt("Fuel", fuel.getCount());
        tag.putInt("FuelProgress", fuelProgress);
        tag.putInt("Overfed", overfed);
        tag.putString("Status", status.name());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        mass = tag.getInt("Mass");
        limit = tag.getInt("Limit");
        tanks = tag.getInt("Tanks");
        fuel = tag.getInt("Fuel") > 0 ? new ItemStack(ReactorContent.BIO_FUEL.get(), tag.getInt("Fuel")) : ItemStack.EMPTY;
        fuelProgress = tag.getInt("FuelProgress");
        overfed = tag.getInt("Overfed");
        status = Status.NO_TANK;
        for (Status value : Status.values()) if (value.name().equals(tag.getString("Status"))) status = value;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean full = mass > limit && limit > 0;
        Goggles.line(tooltip, getBlockState().getBlock().getName(), ChatFormatting.WHITE);
        Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.bioreactor.status." + status.name().toLowerCase(java.util.Locale.ROOT)),
                isRunning(status) ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.bioreactor.mass", mass, limit), full ? ChatFormatting.RED : ChatFormatting.GRAY);
        if (full) Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.bioreactor.overfed"), ChatFormatting.RED);
        if (!fuel.isEmpty()) Goggles.line(tooltip, Component.translatable("goggles.sporeaddon.bioreactor.fuel", fuel.getCount()), ChatFormatting.GRAY);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    /** Slot 0 swallows everything edible, slot 1 gives fuel. */
    private final class Items implements IItemHandler {
        @Override
        public int getSlots() { return 2; }

        @Override
        public ItemStack getStackInSlot(int slot) { return slot == 1 ? fuel : ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || massOf(stack) == 0) return stack;
            if (!simulate) swallow(stack, stack.getCount());
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot == 1 ? takeFuel(amount, simulate) : ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && massOf(stack) > 0; }
    }
}
