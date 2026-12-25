package com.Harbinger.sporeaddon;


import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.Spore.Sentities.Utility.InfectionTendril;
import com.Harbinger.Spore.Sentities.Utility.ScentEntity;
import com.Harbinger.sporeaddon.util.InfectionCleaner;
import com.Harbinger.sporeaddon.util.IntDataSlots;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.minecraft.world.inventory.ContainerData;

import org.jetbrains.annotations.Nullable;

import java.util.List;

import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public class ModularCDUBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final TagKey<Item> fungalItems = ItemTags.create(ResourceLocation.parse("spore:weapons"));

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public static final int MAX_ENERGY = 100000;
    private static final int BASE_AREA = 25;

    private final ModEnergyStorage energyStorage = new ModEnergyStorage(MAX_ENERGY, 5000, 0);
    private final FluidTank fluidTank = new FluidTank(10000, stack -> stack.getFluid() == net.minecraft.world.level.material.Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final ItemStackHandler itemHandler = new ItemStackHandler(6) {
        @Override
        protected void onContentsChanged(int slot) {
            modules = null;
            setChanged();
        }

        @Override
        protected void onLoad() {
            modules = null;
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
            nbt.putInt("Size", 6);
            super.deserializeNBT(provider, nbt);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            Item item = stack.getItem();
            return item == AddonItems.SPEED_MODIFIER.get() ||
                   item == AddonItems.RADIUS_MODIFIER.get() ||
                   item == AddonItems.EFFICIENCY_MODIFIER.get() ||
                   item == AddonItems.FIRE_DAMAGE_MODIFIER.get() ||
                   item == AddonItems.SUFFOCATION_DAMAGE_MODIFIER.get() ||
                   item == AddonItems.FROST_DAMAGE_MODIFIER.get() ||
                   item == AddonItems.DESTRUCTION_DAMAGE_MODIFIER.get() ||
                   item == AddonItems.IMMUNITY_MODIFIER.get();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };

    public int currentEnergyCost = 0;
    public int currentWaterCost = 0;

    public final ContainerData dataAccess = new IntDataSlots(
            energyStorage::getEnergyStored,
            fluidTank::getFluidAmount,
            () -> currentEnergyCost,
            () -> currentWaterCost);

    /** Installed modules, counted once and again only after the inventory changes. */
    @Nullable
    private Modules modules;

    // The area is cleaned a slice per tick instead of all at once
    private BlockPos scanOrigin = BlockPos.ZERO;
    private int scanSize = 0;
    private int scanIndex = 0;
    private int scanVolume = 0;
    private int scanPerTick = 0;

    public int blockHealth = 20;
    public CDUDecoyEntity decoy;

    private record Modules(int speed, int radius, int efficiency, int fire, int suffocation, int frost,
                           int destruction, int immunity) {
        int active() { return speed + radius + fire + suffocation + frost + destruction; }
        int tickRate() { return Math.max(20, 200 - speed * 40); }
    }

    public ModularCDUBlockEntity(BlockPos pos, BlockState state) {
        super(AddonBlockEntities.MODULAR_CDU_BE.get(), pos, state);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new software.bernie.geckolib.animation.AnimationController<>(this, "controller", 0, this::predicate));
        controllers.add(new software.bernie.geckolib.animation.AnimationController<>(this, "infected_controller", 0, this::infectedPredicate));
    }

    private software.bernie.geckolib.animation.PlayState predicate(software.bernie.geckolib.animation.AnimationState<ModularCDUBlockEntity> event) {
        if (this.getBlockState().hasProperty(ModularCDUBlock.LIT) && this.getBlockState().getValue(ModularCDUBlock.LIT)) {
            event.getController().setAnimation(software.bernie.geckolib.animation.RawAnimation.begin().thenLoop("animation"));
            return software.bernie.geckolib.animation.PlayState.CONTINUE;
        }
        event.getController().forceAnimationReset();
        return software.bernie.geckolib.animation.PlayState.STOP;
    }

    private software.bernie.geckolib.animation.PlayState infectedPredicate(software.bernie.geckolib.animation.AnimationState<ModularCDUBlockEntity> event) {
        if (this.getBlockState().hasProperty(ModularCDUBlock.INFECTED) && this.getBlockState().getValue(ModularCDUBlock.INFECTED)) {
            event.getController().setAnimation(software.bernie.geckolib.animation.RawAnimation.begin().thenLoop("infected"));
            return software.bernie.geckolib.animation.PlayState.CONTINUE;
        }
        event.getController().forceAnimationReset();
        return software.bernie.geckolib.animation.PlayState.STOP;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    public IEnergyStorage getEnergyStorage() { return energyStorage; }
    public IFluidHandler getFluidHandler() { return fluidTank; }
    public IItemHandler getItemHandler() { return itemHandler; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ModularCDUBlockEntity be) {
        if (state.getValue(ModularCDUBlock.INFECTED)) return;

        // Spore AI attraction and block breaking
        if ((level.getGameTime() + pos.hashCode()) % 20 == 0) {
            AABB aggroBox = new AABB(pos).inflate(32);
            List<com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity> infectedList = level.getEntitiesOfClass(com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity.class, aggroBox);
            
            if (!infectedList.isEmpty() && state.getValue(ModularCDUBlock.LIT)) {
                if (be.decoy == null || be.decoy.isRemoved()) {
                    List<CDUDecoyEntity> existing = level.getEntitiesOfClass(CDUDecoyEntity.class, new AABB(pos));
                    if (!existing.isEmpty()) {
                        be.decoy = existing.get(0);
                    }
                    if (be.decoy == null || be.decoy.isRemoved()) {
                        be.decoy = new CDUDecoyEntity(AddonEntities.CDU_DECOY.get(), level);
                        be.decoy.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                        level.addFreshEntity(be.decoy);
                    }
                }
            } else if (be.decoy != null) {
                be.decoy.discard();
                be.decoy = null;
            }

            if (be.decoy != null && be.decoy.isAlive()) {
                float damageTaken = be.decoy.takeAbsorbedDamage();
                if (damageTaken > 0) {
                    be.blockHealth -= Mth.ceil(damageTaken);
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1f);
                    be.setChanged();
                    
                    if (be.blockHealth <= 0) {
                        if (be.modules().immunity() == 0) {
                            level.setBlock(pos, state.setValue(ModularCDUBlock.INFECTED, true).setValue(ModularCDUBlock.LIT, false), 3);
                            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
                        } else {
                            level.destroyBlock(pos, true);
                        }
                        if (be.decoy != null) {
                            be.decoy.discard();
                            be.decoy = null;
                        }
                        return;
                    }
                }
            }

            for (com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity infected : infectedList) {
                if (be.decoy != null && (infected.getTarget() == null || infected.distanceToSqr(Vec3.atCenterOf(pos)) < infected.distanceToSqr(infected.getTarget()))) {
                    infected.setTarget(be.decoy);
                    infected.getNavigation().moveTo(be.decoy, 1.2D);
                }
            }
        }

        be.continueCleaning(level);

        Modules mods = be.modules();
        int tickRate = mods.tickRate();
        int seconds = tickRate / 20;

        int energyCostPerSecond = Math.max(50, 400 + mods.active() * 50 - mods.efficiency() * 150);
        energyCostPerSecond <<= mods.frost(); // every frost module doubles the consumption
        int energyCost = energyCostPerSecond * seconds;
        int waterCost = Math.max(25, 150 + mods.active() * 100 + mods.frost() * 600 - mods.efficiency() * 50);

        be.currentEnergyCost = energyCostPerSecond;
        be.currentWaterCost = waterCost;

        // Offset by position, so that many CDUs do not all work on the same tick
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), tickRate) != 0) return;

        boolean canRun = be.energyStorage.getEnergyStored() >= energyCost && be.fluidTank.getFluidAmount() >= waterCost;

        if (state.getValue(ModularCDUBlock.LIT) != canRun) {
            level.setBlock(pos, state.setValue(ModularCDUBlock.LIT, canRun), 3);
        }

        if (!canRun) return;

        be.energyStorage.extractEnergyInternal(energyCost, false);
        be.fluidTank.drain(waterCost, IFluidHandler.FluidAction.EXECUTE);

        int area = BASE_AREA + mods.radius() * 4;
        be.affectEntities(level, pos, area, mods);
        be.startCleaning(pos, area, tickRate);
        be.setChanged();
    }

    private Modules modules() {
        if (modules == null) {
            modules = new Modules(
                    countModifier(AddonItems.SPEED_MODIFIER.get()),
                    countModifier(AddonItems.RADIUS_MODIFIER.get()),
                    countModifier(AddonItems.EFFICIENCY_MODIFIER.get()),
                    countModifier(AddonItems.FIRE_DAMAGE_MODIFIER.get()),
                    countModifier(AddonItems.SUFFOCATION_DAMAGE_MODIFIER.get()),
                    countModifier(AddonItems.FROST_DAMAGE_MODIFIER.get()),
                    countModifier(AddonItems.DESTRUCTION_DAMAGE_MODIFIER.get()),
                    countModifier(AddonItems.IMMUNITY_MODIFIER.get()));
        }
        return modules;
    }

    private int countModifier(Item modifierItem) {
        int count = 0;
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (itemHandler.getStackInSlot(i).is(modifierItem)) count++;
        }
        return count;
    }

    private void startCleaning(BlockPos pos, int area, int ticks) {
        scanOrigin = pos.offset(-area / 2, -area / 2, -area / 2);
        scanSize = area / 2 * 2 + 1;
        scanVolume = scanSize * scanSize * scanSize;
        scanPerTick = Mth.positiveCeilDiv(scanVolume, ticks);
        scanIndex = 0;
    }

    private void continueCleaning(Level level) {
        int end = Math.min(scanVolume, scanIndex + scanPerTick);
        for (; scanIndex < end; scanIndex++) {
            BlockPos target = scanOrigin.offset(
                    scanIndex % scanSize,
                    scanIndex / scanSize % scanSize,
                    scanIndex / (scanSize * scanSize));
            if (level.isLoaded(target)) InfectionCleaner.cleanGradually(level, target, level.random);
        }
    }

    private void affectEntities(Level level, BlockPos pos, int area, Modules mods) {
        AABB aabb = AABB.ofSize(Vec3.atCenterOf(pos), area, area, area);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, aabb)) {
            if (entity instanceof Player player) {
                for (ItemStack stack : player.getArmorSlots()) {
                    if (stack.is(fungalItems)) {
                        addFrostbite(player, 600);
                        break;
                    }
                }
                continue;
            }
            if (entity instanceof ScentEntity || entity instanceof InfectionTendril) {
                entity.discard();
                continue;
            }
            if (entity.getType().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES)) addFrostbite(entity, 1200);
            if (!SporeMobs.isSpore(entity)) continue;

            if (mods.fire() > 0) {
                hurtByModule(entity, level.damageSources().inFire(), mods.fire() * 2.0F);
                entity.igniteForSeconds(mods.fire() * 3);
            }
            if (mods.suffocation() > 0) {
                hurtByModule(entity, level.damageSources().drown(), mods.suffocation() * 2.0F);
            }
            if (mods.frost() > 0) {
                hurtByModule(entity, level.damageSources().freeze(), mods.frost() * 5.0F);
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, mods.frost()));
            }
            if (mods.destruction() > 0) {
                hurtByModule(entity, level.damageSources().magic(), mods.destruction() * 2.0F);
            }
        }
    }

    /** Different modules hit in the same tick, so the usual damage immunity would swallow all but the first. */
    private static void hurtByModule(LivingEntity entity, DamageSource source, float amount) {
        entity.invulnerableTime = 0;
        entity.hurt(source, amount);
    }

    private static void addFrostbite(LivingEntity entity, int duration) {
        MobEffectInstance current = entity.getEffect(Seffects.FROSTBITE);
        int amplifier = current == null ? 0 : current.getAmplifier() + 1;
        entity.addEffect(new MobEffectInstance(Seffects.FROSTBITE, duration, amplifier));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energyStorage.getEnergyStored());
        tag.put("Inventory", itemHandler.serializeNBT(registries));
        CompoundTag fluidTag = new CompoundTag();
        fluidTank.writeToNBT(registries, fluidTag);
        tag.put("Fluid", fluidTag);
        tag.putInt("BlockHealth", blockHealth);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) energyStorage.setEnergy(tag.getInt("Energy"));
        if (tag.contains("Inventory")) itemHandler.deserializeNBT(registries, tag.getCompound("Inventory"));
        if (tag.contains("Fluid")) fluidTank.readFromNBT(registries, tag.getCompound("Fluid"));
        if (tag.contains("BlockHealth")) blockHealth = tag.getInt("BlockHealth");
    }

    private class ModEnergyStorage extends EnergyStorage {
        public ModEnergyStorage(int capacity, int maxReceive, int maxExtract) { super(capacity, maxReceive, maxExtract); }
        public void extractEnergyInternal(int maxExtract, boolean simulate) {
            int energyExtracted = Math.min(energy, maxExtract);
            if (!simulate) energy -= energyExtracted;
        }
        public void setEnergy(int energy) { this.energy = energy; }
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int received = super.receiveEnergy(maxReceive, simulate);
            if (received > 0 && !simulate) setChanged();
            return received;
        }
    }

    @Override
    public void setRemoved() {
        if (decoy != null) {
            decoy.discard();
            decoy = null;
        }
        super.setRemoved();
    }
}
