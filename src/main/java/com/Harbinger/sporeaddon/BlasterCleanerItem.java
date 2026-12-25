package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.compat.CuriosCompat;
import com.Harbinger.sporeaddon.util.InfectionCleaner;
import com.Harbinger.sporeaddon.util.SporeMobs;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import com.Harbinger.sporeaddon.client.model.BlasterCleanerModel;

public class BlasterCleanerItem extends Item implements GeoItem {
    public static final int MAX_ENERGY = 100000;
    public static final int ENERGY_PER_SHOT = 50000;
    public static final int RANGE = 124;
    private static final int BEAM_RADIUS = 2;
    private static final ResourceLocation ICE_CANISTER = ResourceLocation.fromNamespaceAndPath("spore", "ice_canister");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public BlasterCleanerItem(Properties properties) {
        super(properties);
        software.bernie.geckolib.animatable.SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 0, event -> {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("animation"));
            return software.bernie.geckolib.animation.PlayState.CONTINUE;
        })
        .triggerableAnim("shoot", RawAnimation.begin().thenPlay("attacke"))
        );
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private GeoItemRenderer<BlasterCleanerItem> renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new GeoItemRenderer<>(new BlasterCleanerModel());
                }
                return this.renderer;
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide()) {
            if (!player.isCreative()) {
                // Check everything first, so that a failed shot does not eat a canister
                int energy = getEnergy(stack);
                ItemStack canister = findCanister(player);
                if (energy < ENERGY_PER_SHOT || canister.isEmpty()) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            canister.isEmpty() ? "message.sporeaddon.blaster.no_canister" : "message.sporeaddon.blaster.no_energy",
                            ENERGY_PER_SHOT), true);
                    return InteractionResultHolder.fail(stack);
                }
                canister.shrink(1);
                setEnergy(stack, energy - ENERGY_PER_SHOT);
            }

            // Sound like Warden
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.0F, 1.0F);

            Vec3 startPos = player.getEyePosition();
            Vec3 lookVec = player.getLookAngle();
            Vec3 endPos = startPos.add(lookVec.scale(RANGE));

            ServerLevel serverLevel = (ServerLevel) level;

            // Spawn Particles along the line
            for (int i = 1; i <= RANGE; i++) {
                Vec3 particlePos = startPos.add(lookVec.scale(i));
                serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, particlePos.x, particlePos.y, particlePos.z, 1, 0, 0, 0, 0.0);
            }

            AABB hitbox = new AABB(startPos, endPos).inflate(2.0D);
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, hitbox, SporeMobs::isSpore)) {
                if (entity.getBoundingBox().inflate(1.0D).clip(startPos, endPos).isPresent()) {
                    SporeMobs.purge(entity);
                }
            }

            cleanAlongBeam(level, startPos, lookVec);

            triggerAnim(player, GeoItem.getOrAssignId(stack, serverLevel), "controller", "shoot");

            player.getCooldowns().addCooldown(this, 40); // 2 seconds cooldown
        }

        return InteractionResultHolder.consume(stack);
    }

    private static ItemStack findCanister(Player player) {
        Item canister = BuiltInRegistries.ITEM.get(ICE_CANISTER);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack candidate = player.getInventory().getItem(i);
            if (candidate.is(canister)) return candidate;
        }
        return ItemStack.EMPTY;
    }

    /** Walks along the beam and cleans what is close to it, instead of testing the whole box the beam spans. */
    private static void cleanAlongBeam(Level level, Vec3 start, Vec3 direction) {
        LongOpenHashSet visited = new LongOpenHashSet();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int step = 0; step <= RANGE; step++) {
            BlockPos center = BlockPos.containing(start.add(direction.scale(step)));
            if (!level.isLoaded(center)) break;
            for (int dx = -BEAM_RADIUS; dx <= BEAM_RADIUS; dx++) {
                for (int dy = -BEAM_RADIUS; dy <= BEAM_RADIUS; dy++) {
                    for (int dz = -BEAM_RADIUS; dz <= BEAM_RADIUS; dz++) {
                        cursor.setWithOffset(center, dx, dy, dz);
                        Vec3 toBlock = Vec3.atCenterOf(cursor).subtract(start);
                        double along = toBlock.dot(direction);
                        if (along < 0 || along > RANGE) continue;
                        if (toBlock.distanceToSqr(direction.scale(along)) > BEAM_RADIUS * BEAM_RADIUS) continue;
                        if (visited.add(cursor.asLong()) && level.isLoaded(cursor)) {
                            InfectionCleaner.cleanFully(level, cursor.immutable(), true);
                        }
                    }
                }
            }
        }
    }

    public static int getEnergy(ItemStack stack) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getInt("Energy");
    }

    public static void setEnergy(ItemStack stack, int energy) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putInt("Energy", Math.max(0, Math.min(energy, MAX_ENERGY)));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getEnergy(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getEnergy(stack) / MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x00FFFF; // Cyan color for energy
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.blaster_cleaner.desc").withStyle(net.minecraft.ChatFormatting.AQUA));
        tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.energy", getEnergy(stack), MAX_ENERGY).withStyle(net.minecraft.ChatFormatting.YELLOW));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!level.isClientSide && entity instanceof Player player) {
            if (level.getGameTime() % 20 == 0) { // Check every second
                int currentEnergy = getEnergy(stack);
                if (currentEnergy < MAX_ENERGY) {
                    chargeFromInventory(player, stack, MAX_ENERGY - currentEnergy);
                }
            }
        }
    }

    private void chargeFromInventory(Player player, ItemStack blaster, int needed) {
        for (ItemStack itemStack : player.getInventory().items) {
            if (itemStack != blaster && !itemStack.isEmpty()) {
                needed -= extractEnergyFromItem(itemStack, blaster, needed);
                if (needed <= 0) return;
            }
        }
        for (ItemStack itemStack : player.getInventory().armor) {
            if (!itemStack.isEmpty()) {
                needed -= extractEnergyFromItem(itemStack, blaster, needed);
                if (needed <= 0) return;
            }
        }
        if (!player.getInventory().offhand.isEmpty() && !player.getInventory().offhand.get(0).isEmpty()) {
            needed -= extractEnergyFromItem(player.getInventory().offhand.get(0), blaster, needed);
            if (needed <= 0) return;
        }

        net.neoforged.neoforge.items.IItemHandler curios = CuriosCompat.equipped(player);
        if (curios == null) return;
        for (int i = 0; i < curios.getSlots(); i++) {
            ItemStack stack = curios.getStackInSlot(i);
            if (!stack.isEmpty()) {
                needed -= extractEnergyFromItem(stack, blaster, needed);
                if (needed <= 0) return;
            }
        }
    }

    private int extractEnergyFromItem(ItemStack provider, ItemStack receiver, int maxExtract) {
        net.neoforged.neoforge.energy.IEnergyStorage energyStorage = provider.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
        if (energyStorage != null && energyStorage.canExtract()) {
            String registryName = BuiltInRegistries.ITEM.getKey(provider.getItem()).toString();
            if (registryName.contains("backpack") || registryName.contains("sophisticated")) {
                int extracted = energyStorage.extractEnergy(maxExtract, false);
                if (extracted > 0) {
                    setEnergy(receiver, getEnergy(receiver) + extracted);
                    return extracted;
                }
            }
        }
        return 0;
    }
}
