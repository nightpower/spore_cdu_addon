package com.Harbinger.sporeaddon.industry.defence;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class SprayerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    static final int CAPACITY = 4000, INTERVAL = 10;

    private boolean unsent;
    private final FluidTank tank = new FluidTank(CAPACITY, stack -> Spray.of(stack) != null) {
        @Override
        protected void onContentsChanged() {
            setChanged();
            unsent = true;
        }
    };

    public SprayerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(INTERVAL);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Pipes connect to every side but the nozzle. */
    @Nullable
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return side == getBlockState().getValue(SprayerBlock.FACING) ? null : tank;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!(level instanceof ServerLevel server)) return;
        if (!server.hasNeighborSignal(worldPosition)) spray(server);
        if (unsent) {
            unsent = false;
            sendData();
        }
    }

    private void spray(ServerLevel server) {
        Spray spray = Spray.of(tank.getFluid());
        int use = DefenceConfig.SPRAYER_USE.get();
        if (spray == null || tank.getFluidAmount() < use) return;

        // On a ship both the place and the direction differ from those of the block
        Vec3 center = Vec3.atCenterOf(worldPosition);
        Vec3 front = center.add(Vec3.atLowerCornerOf(getBlockState().getValue(SprayerBlock.FACING).getNormal()));
        Vec3 seen = ShipSpace.toWorld(server, center);
        Vec3 direction = ShipSpace.toWorld(server, front).subtract(seen).normalize();
        Vec3 nozzle = seen.add(direction.scale(0.6));
        if (!server.isLoaded(BlockPos.containing(nozzle))) return;
        tank.drain(use, IFluidHandler.FluidAction.EXECUTE);
        spray.release(server, nozzle, direction, DefenceConfig.SPRAYER_BLOCKS.get());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        tank.readFromNBT(registries, tag.getCompound("Tank"));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return containedFluidTooltip(tooltip, isPlayerSneaking, tank);
    }
}
