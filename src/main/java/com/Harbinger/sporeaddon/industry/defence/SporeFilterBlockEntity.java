package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.industry.CleanAir;
import com.Harbinger.sporeaddon.util.SporeMobs;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SporeFilterBlockEntity extends KineticBlockEntity implements CleanAir.Source {
    private static final int SCAN_INTERVAL = 60, CLEAN_INTERVAL = 20;

    private Room room = Room.NONE;
    private int scanIn;
    // What the goggles show
    private boolean closed;
    private int volume;

    public SporeFilterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server) CleanAir.add(server, this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel server) CleanAir.remove(server, this);
    }

    /** Zero speed also means an overstressed network. */
    public boolean isWorking() { return Math.abs(getSpeed()) >= DefenceConfig.FILTER_MIN_SPEED.get(); }

    private BlockPos front() { return worldPosition.relative(getBlockState().getValue(SporeFilterBlock.FACING)); }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        boolean working = isWorking();
        if (getBlockState().getValue(SporeFilterBlock.LIT) != working) {
            level.setBlock(worldPosition, getBlockState().setValue(SporeFilterBlock.LIT, working), Block.UPDATE_CLIENTS);
        }
        if (!working) {
            scanIn = 0;
            return;
        }
        if (--scanIn <= 0) {
            scanIn = SCAN_INTERVAL;
            room = Room.find(server, front(), DefenceConfig.FILTER_VOLUME.get());
            if (closed != room.closed() || volume != room.volume()) {
                closed = room.closed();
                volume = room.volume();
                notifyUpdate();
            }
        }
        if (scanIn % CLEAN_INTERVAL == 0) clean(server);
    }

    private void clean(ServerLevel server) {
        int radius = DefenceConfig.FILTER_OPEN_RADIUS.get();
        AABB area = room.closed() ? room.bounds() : new AABB(front()).inflate(radius);
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.hasEffect(Seffects.MYCELIUM) && !SporeMobs.isSpore(entity))) {
            if (cleans(BlockPos.containing(entity.getEyePosition()))) entity.removeEffect(Seffects.MYCELIUM);
        }
        Vec3 out = Vec3.atCenterOf(front());
        server.sendParticles(ParticleTypes.CLOUD, out.x, out.y, out.z, 2, 0.2, 0.2, 0.2, 0.01);
    }

    @Override
    public boolean cleans(BlockPos pos) {
        if (isRemoved() || !isWorking()) return false;
        if (room.closed()) return room.reaches(pos);
        int radius = DefenceConfig.FILTER_OPEN_RADIUS.get();
        return pos.distSqr(front()) <= radius * radius;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putBoolean("Closed", closed);
            tag.putInt("Volume", volume);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            closed = tag.getBoolean("Closed");
            volume = tag.getInt("Volume");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String key = "goggles.sporeaddon.spore_filter";
        tooltip.add(Component.literal("    ").append(Component.translatable(key)));
        if (!isWorking()) {
            line(tooltip, Component.translatable(isOverStressed() ? key + ".overstressed" : key + ".stopped", DefenceConfig.FILTER_MIN_SPEED.get()), ChatFormatting.RED);
        } else if (closed) {
            line(tooltip, Component.translatable(key + ".closed", volume), ChatFormatting.GREEN);
        } else {
            line(tooltip, Component.translatable(key + ".open", DefenceConfig.FILTER_OPEN_RADIUS.get()), ChatFormatting.GOLD);
        }
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    private static void line(List<Component> tooltip, Component text, ChatFormatting colour) {
        tooltip.add(Component.literal("     ").append(text.copy().withStyle(colour)));
    }
}
