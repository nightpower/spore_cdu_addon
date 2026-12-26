package com.Harbinger.sporeaddon.industry;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.InfectionDelay;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.mixin.TorquePropagatorAccessor;
import com.Harbinger.sporeaddon.protection.Protection;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Flesh that grows over Create's machines: first they take more stress, at 100 percent they jam the whole network. */
public final class MachineInfection {
    public static final int JAMMED = 100;
    /** Machines that are flesh themselves. */
    public static final TagKey<Block> IMMUNE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "never_overgrown"));

    static final int INTERVAL = 100;
    private static final int PROBES = 8, REACH = 3, SPREADS_FROM = 60, STEP = 10, SCRAPED = 25, WASHED = 15;
    /** More than any network can carry, but small enough for Create's float sums to stay exact. */
    private static final float JAM_STRESS = 100_000;

    private MachineInfection() {}

    /** How overgrown it is, in percent. */
    public static int overgrowth(@Nullable BlockEntity machine) {
        return machine != null && machine.hasData(AddonAttachments.OVERGROWTH) ? machine.getData(AddonAttachments.OVERGROWTH) : 0;
    }

    /** Stress impact the flesh adds, before Create multiplies it by the speed. */
    public static float extraStress(BlockEntity machine) {
        int amount = overgrowth(machine);
        if (amount >= JAMMED) return JAM_STRESS;
        return amount / STEP * STEP / (float) JAMMED * IndustryConfig.OVERGROWTH_STRESS.get().floatValue();
    }

    public static void set(KineticBlockEntity machine, int amount) {
        int before = overgrowth(machine);
        amount = Math.clamp(amount, 0, JAMMED);
        if (amount == before) return;
        machine.setData(AddonAttachments.OVERGROWTH, amount);
        // The network only has to hear of it when the stress is another one
        if (amount / STEP != before / STEP && machine.hasNetwork() && !machine.getLevel().isClientSide) {
            machine.getOrCreateNetwork().updateStressFor(machine, machine.calculateStressApplied());
        }
    }

    /** Takes flesh off the machine at this position. Returns whether there was any. */
    public static boolean clean(Level level, BlockPos pos, int amount) {
        if (level.isClientSide) return false;
        KineticBlockEntity machine = machineAt(level, pos);
        if (machine == null || overgrowth(machine) == 0) return false;
        set(machine, overgrowth(machine) - amount);
        return true;
    }

    @Nullable
    private static KineticBlockEntity machineAt(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).hasBlockEntity()) return null;
        return level.getBlockEntity(pos) instanceof KineticBlockEntity machine ? whole(machine) : null;
    }

    /** All of a belt counts as its first block, the only one that takes stress. */
    @Nullable
    private static KineticBlockEntity whole(KineticBlockEntity machine) {
        return machine instanceof BeltBlockEntity belt ? belt.getControllerBE() : machine;
    }

    /** Every machine of the level that is part of a turning network, jammed ones as well. */
    static List<KineticBlockEntity> machines(ServerLevel level) {
        Map<Long, KineticNetwork> networks = TorquePropagatorAccessor.getNetworks().get(level);
        List<KineticBlockEntity> machines = new ArrayList<>();
        if (networks == null) return machines;
        for (KineticNetwork network : networks.values()) {
            for (KineticBlockEntity machine : network.members.keySet()) {
                if (!machine.isRemoved() && level.isLoaded(machine.getBlockPos())) machines.add(machine);
            }
        }
        return machines;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 0) return;
        List<KineticBlockEntity> machines = machines(level);
        for (KineticBlockEntity machine : machines) {
            if (machine instanceof EncasedFanBlockEntity fan) wash(level, fan);
        }
        if (!IndustryConfig.OVERGROWTH.get() || !InfectionDelay.hasStarted(level)) return;
        for (KineticBlockEntity machine : machines) grow(level, machine);
    }

    /** Lets flesh creep onto the machine if there is infection around it. */
    public static void grow(ServerLevel level, KineticBlockEntity member) {
        KineticBlockEntity machine = whole(member);
        if (machine == null || overgrowth(machine) >= JAMMED || machine.getBlockState().is(IMMUNE)) return;
        BlockPos pos = member.getBlockPos();
        if (!touchesInfection(level, member, level.random) || Protection.covers(level, pos) || CleanAir.covers(level, pos)) return;
        set(machine, overgrowth(machine) + IndustryConfig.OVERGROWTH_SPEED.get());
        if (overgrowth(machine) >= JAMMED) level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 1, 0.5F);
    }

    /** Looks at a few random blocks, so that more infection around means faster growth. */
    private static boolean touchesInfection(ServerLevel level, KineticBlockEntity machine, RandomSource random) {
        for (int i = 0; i < PROBES; i++) {
            BlockPos probe = machine.getBlockPos().offset(random.nextIntBetweenInclusive(-REACH, REACH),
                    random.nextIntBetweenInclusive(-REACH, REACH), random.nextIntBetweenInclusive(-REACH, REACH));
            if (!level.isLoaded(probe)) continue;
            BlockState state = level.getBlockState(probe);
            if (state.isAir()) continue;
            if (Protection.isInfection(state)) return true;
            if (IndustryConfig.OVERGROWTH_SPREADS.get() && state.hasBlockEntity()
                    && level.getBlockEntity(probe) instanceof KineticBlockEntity other && other != machine
                    && overgrowth(whole(other)) >= SPREADS_FROM) return true;
        }
        return false;
    }

    /** A fan that blows through water washes everything in its stream, and the block that stops it. */
    private static void wash(ServerLevel level, EncasedFanBlockEntity fan) {
        AirCurrent air = fan.getAirCurrent();
        if (air == null || air.direction == null || fan.getSpeed() == 0 || air.maxDistance <= 0) return;
        int end = (int) Math.ceil(air.maxDistance) + 1;
        for (int i = 1; i <= end; i++) {
            if (air.getTypeAt(Math.min(i, air.maxDistance)) == AllFanProcessingTypes.SPLASHING) {
                clean(level, fan.getBlockPos().relative(air.direction, i), WASHED);
            }
        }
    }

    /** An axe scrapes the flesh off, a disinfector removes all of it. */
    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        KineticBlockEntity machine = machineAt(level, pos);
        if (overgrowth(machine) == 0) return;
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        boolean disinfect = stack.is(AddonItems.DISINFECTOR.get());
        if (!disinfect && !stack.canPerformAction(ItemAbilities.AXE_SCRAPE)) return;

        if (!level.isClientSide) {
            set(machine, disinfect ? 0 : overgrowth(machine) - SCRAPED);
            if (disinfect) stack.consume(1, player);
            else stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
            level.playSound(null, pos, disinfect ? SoundEvents.BREWING_STAND_BREW : SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1, 0.9F);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
