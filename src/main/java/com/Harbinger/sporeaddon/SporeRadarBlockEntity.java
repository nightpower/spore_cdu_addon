package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.compat.CreateRadarCompat;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import java.util.List;


import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.EnergyStorage;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class SporeRadarBlockEntity extends BlockEntity implements GeoBlockEntity, net.minecraft.world.MenuProvider {
    public static final int HIGHLIGHT_DURATION_TICKS = 100; // 5 seconds
    public static final int BASE_ENERGY_PER_ROTATION = 5000;
    public static final int ENERGY_PER_BLOCK_RANGE = 100;
    public static final int MAX_ENERGY = 100000;

    /** Accepts energy from any side; only the radar itself can spend it. */
    private final RadarEnergy energyStorage = new RadarEnergy();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final int LINK_CHECK_INTERVAL = 40;

    @Nullable
    private BlockPos radarPos;
    private float lastRadarAngle = -1;
    private float accumulatedAngle = 0;

    private int detectedMobs = 0;
    private int radarRange = 0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> SporeRadarBlockEntity.this.detectedMobs;
                case 1 -> SporeRadarBlockEntity.this.radarRange;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> SporeRadarBlockEntity.this.detectedMobs = value;
                case 1 -> SporeRadarBlockEntity.this.radarRange = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public SporeRadarBlockEntity(BlockPos pos, BlockState state) {
        super(AddonBlockEntities.SPORE_RADAR_BE.get(), pos, state);
    }

    public EnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SporeRadarBlockEntity entity) {
        if (level.isClientSide()) return;

        BlockEntity radar = entity.findRadar((ServerLevel) level, pos);
        if (radar != null) {
            entity.processRadarRotation(level, pos, radar);
        } else {
            entity.lastRadarAngle = -1;
            entity.accumulatedAngle = 0;
            entity.detectedMobs = 0;
            entity.radarRange = 0;
        }
    }

    public static int energyPerRotation(float range) {
        return Math.min(MAX_ENERGY, BASE_ENERGY_PER_ROTATION + (int) (range * ENERGY_PER_BLOCK_RANGE));
    }

    /** The search looks at hundreds of blocks, so its result is kept and only refreshed now and then. */
    @Nullable
    private BlockEntity findRadar(ServerLevel level, BlockPos pos) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), LINK_CHECK_INTERVAL) == 0) {
            radarPos = CreateRadarCompat.findRadar(level, pos);
        }
        if (radarPos == null || !level.isLoaded(radarPos)) return null;
        BlockEntity radar = level.getBlockEntity(radarPos);
        return CreateRadarCompat.isRadar(radar) ? radar : null;
    }

    private void processRadarRotation(Level level, BlockPos pos, BlockEntity radar) {
        float currentAngle = CreateRadarCompat.angle(radar);
        if (lastRadarAngle == -1) {
            lastRadarAngle = currentAngle;
            return;
        }

        accumulatedAngle += Math.abs(Mth.wrapDegrees(currentAngle - lastRadarAngle));
        lastRadarAngle = currentAngle;

        if (accumulatedAngle >= 360) {
            accumulatedAngle -= 360;
            onFullRotation(level, pos, CreateRadarCompat.range(radar));
        }
    }

    private void onFullRotation(Level level, BlockPos pos, float range) {
        this.radarRange = (int) range;
        if (energyStorage.spend(energyPerRotation(range))) {
            setChanged();
            scanAndHighlight(level, pos, range);
        } else {
            this.detectedMobs = 0;
        }
    }

    private class RadarEnergy extends EnergyStorage {
        RadarEnergy() { super(MAX_ENERGY, MAX_ENERGY, 0); }

        boolean spend(int amount) {
            if (energy < amount) return false;
            energy -= amount;
            return true;
        }

        void load(int amount) { energy = Mth.clamp(amount, 0, capacity); }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int received = super.receiveEnergy(toReceive, simulate);
            if (received > 0 && !simulate) setChanged();
            return received;
        }
    }

    private void scanAndHighlight(Level level, BlockPos pos, float range) {
        AABB scanBox = new AABB(pos).inflate(range);
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, scanBox, SporeMobs::isSpore);

        int count = 0;
        for (LivingEntity entity : entities) {
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, HIGHLIGHT_DURATION_TICKS));
            count++;
        }
        this.detectedMobs = count;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.sporeaddon.spore_radar");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SporeRadarMenu(id, inventory, this.containerData);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energyStorage.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) {
            energyStorage.load(tag.getInt("Energy"));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, event -> {
            // Play an idle animation if one exists in the geo.json, e.g., "animation.radar.idle"
            return event.setAndContinue(RawAnimation.begin().thenLoop("animation.radar.idle"));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
