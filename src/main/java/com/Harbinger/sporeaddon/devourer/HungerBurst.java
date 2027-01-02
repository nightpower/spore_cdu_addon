package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The devourer's burst: hold the key, shake, blow up. Tentacles shoot out to all sides and everything they drag in is eaten.
 * It lives on a charge of its own that only infected mobs fill.
 */
public final class HungerBurst {
    /** One more with every level, in this order. */
    private static final List<Buff> BUFFS = List.of(new Buff(MobEffects.DAMAGE_BOOST, 1), new Buff(MobEffects.REGENERATION, 1),
            new Buff(MobEffects.DAMAGE_RESISTANCE, 1), new Buff(MobEffects.MOVEMENT_SPEED, 1), new Buff(MobEffects.ABSORPTION, 3));
    private static final double FULL = 1 - 1.0E-6;

    private record Buff(Holder<MobEffect> effect, int amplifier) {}

    /** Ticks left until the burst of everyone who holds the key. */
    private static final Map<ServerPlayer, Integer> SHAKING = new WeakHashMap<>();

    private HungerBurst() {}

    public static double radius(int level) { return DevourerConfig.BURST_RADIUS.get() + DevourerConfig.BURST_RADIUS_PER_LEVEL.get() * (level - 1); }

    public static boolean isFull(DevourerState state) { return state.charge() >= FULL; }

    /** Only infected mobs count, and only once the mutation is there. */
    public static void charge(ServerPlayer player, LivingEntity eaten) {
        if (!Mutations.has(player, Mutation.HUNGER_BURST) || !SporeMobs.isSpore(eaten) || Mandara.isFlowered(eaten) || !(eaten instanceof Mob mob)) return;
        DevourerState state = Devourer.get(player);
        if (isFull(state)) return;
        DevourerState charged = state.withCharge(state.charge()
                + (Food.of(mob) == Food.ELITE ? DevourerConfig.BURST_CHARGE_ELITE : DevourerConfig.BURST_CHARGE).get());
        Devourer.set(player, charged);
        Devourer.sync(player);
        if (!isFull(charged)) return;
        player.displayClientMessage(Component.translatable("message.sporeaddon.burst.ready"), true);
        player.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** The key went down. */
    public static boolean start(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.HUNGER_BURST) || SHAKING.containsKey(player) || Tentacle.isGrabbing(player)) return false;
        double charge = Devourer.get(player).charge();
        if (!isFull(Devourer.get(player))) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.burst.empty", (int) (charge * 100)), true);
            return false;
        }
        int ticks = DevourerConfig.BURST_HOLD.get();
        SHAKING.put(player, ticks);
        show(player, ticks);
        player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.5F, 0.7F);
        return true;
    }

    /** The key was released too early. The charge stays. */
    public static void stop(ServerPlayer player) { if (SHAKING.remove(player) != null) show(player, MutationNetwork.Burst.STOPPED); }

    public static void forget(ServerPlayer player) { SHAKING.remove(player); }

    public static boolean isShaking(ServerPlayer player) { return SHAKING.containsKey(player); }

    public static void tick(ServerPlayer player) {
        Integer left = SHAKING.get(player);
        if (left == null) return;
        if (!player.isAlive() || player.isSpectator() || !Mutations.has(player, Mutation.HUNGER_BURST)) {
            stop(player);
            return;
        }
        if (left % 6 == 0) {
            player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY(0.5), player.getZ(), 12, 0.5, 0.7, 0.5, 0.05);
            player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F,
                    1.5F - 0.8F * left / DevourerConfig.BURST_HOLD.get());
        }
        if (left > 1) {
            SHAKING.put(player, left - 1);
            return;
        }
        SHAKING.remove(player);
        explode(player);
    }

    /** Breaks no blocks. Returns how many mobs the tentacles have caught. */
    public static int explode(ServerPlayer player) {
        int level = Mutations.level(player, Mutation.HUNGER_BURST);
        double radius = radius(level);
        Devourer.set(player, Devourer.get(player).withCharge(0));
        Devourer.sync(player);
        show(player, MutationNetwork.Burst.EXPLODED);

        ServerLevel world = player.serverLevel();
        world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY(0.5), player.getZ(), 1, 0, 0, 0, 0);
        world.sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY(0.5), player.getZ(), 200, radius / 4, 1.5, radius / 4, 0.2);
        world.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3, 0.7F);
        world.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2, 0.6F);

        List<Mob> caught = new ArrayList<>();
        List<Mob> near = new ArrayList<>(world.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius),
                mob -> mob.isAlive() && !Mandara.isFlowered(mob) && mob.distanceToSqr(player) <= radius * radius && player.hasLineOfSight(mob)
                        && !(mob instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null)));
        near.sort(Comparator.comparingDouble(player::distanceToSqr));
        for (Mob mob : near) {
            if (!CommonHooks.onPlayerAttackTarget(player, mob)) continue;
            boolean edible = Devourer.isEdible(mob);
            // The blast weakens strong ones, but leaves the killing to the tentacles
            float damage = DevourerConfig.BURST_DAMAGE.get().floatValue();
            if (edible) damage = Math.min(damage, mob.getHealth() - 1);
            if (damage > 0) mob.hurt(world.damageSources().playerAttack(player), damage);
            if (edible && mob.isAlive() && caught.size() < DevourerConfig.BURST_MOBS.get()) caught.add(mob);
        }
        Tentacle.burst(player, caught, radius);
        shed(player, DevourerConfig.BURST_SHED_SECONDS.get());
        for (Buff buff : BUFFS.subList(0, Math.min(level, BUFFS.size()))) {
            player.addEffect(new MobEffectInstance(buff.effect, DevourerConfig.BURST_BUFF_SECONDS.get() * 20, buff.amplifier));
        }
        return caught.size();
    }

    /** The chitin flies off and has to grow back. Worn armor stays. */
    public static void shed(ServerPlayer player, int seconds) {
        if (seconds <= 0 || !Mutations.has(player, Mutation.CHITIN)) return;
        Mutations.setState(player, Mutations.state(player).withReadyAt(MutationAbilities.CHITIN_SHED, player.level().getGameTime() + seconds * 20L));
        MutationEvents.refreshAttributes(player);
        ItemStack piece = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("spore:armor_plate")));
        if (!piece.isEmpty()) {
            player.serverLevel().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, piece),
                    player.getX(), player.getY(0.6), player.getZ(), 60, 0.3, 0.5, 0.3, 0.3);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.TURTLE_EGG_BREAK, SoundSource.PLAYERS, 1.5F, 0.5F);
        player.displayClientMessage(Component.translatable("message.sporeaddon.burst.shed", seconds), true);
    }

    private static void show(ServerPlayer player, int ticks) {
        if (player.connection != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MutationNetwork.Burst(player.getId(), ticks));
        }
    }

    public static int buffs(Player player) { return Math.min(Mutations.level(player, Mutation.HUNGER_BURST), BUFFS.size()); }
}
