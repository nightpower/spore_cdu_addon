package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.devourer.HungerBurst;
import com.Harbinger.sporeaddon.mutation.skill.Cocoon;
import com.Harbinger.sporeaddon.mutation.skill.FleshMemory;
import com.Harbinger.sporeaddon.mutation.skill.GroundSlam;
import com.Harbinger.sporeaddon.mutation.skill.Harpoon;
import com.Harbinger.sporeaddon.mutation.skill.Heartbeat;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.Offspring;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Abilities used with a key. Every check is done here, a packet only says which key was pressed. */
public final class MutationAbilities {
    public static final String PHEROMONES_ACTIVE = "pheromones_active";

    /** Until then the chitin is gone, blown off by the hunger burst. */
    public static final String CHITIN_SHED = "chitin_shed";

    private MutationAbilities() {}

    public static void use(ServerPlayer player, MutationNetwork.AbilityRequest request) {
        if (!player.isAlive() || player.isSpectator()) return;
        // Nothing else works from inside the shell
        if (Cocoon.isIn(player) && request.ability() != MutationNetwork.Ability.COCOON_STOP) return;
        switch (request.ability()) {
            case CLEAVER -> Mutations.toggleCleaver(player);
            case NIGHT_VISION -> Mutations.toggle(player, Mutation.FACET_VISION);
            case DASH -> dash(player, request.forward(), request.left());
            case WING_BURST -> wingBurst(player);
            case PHEROMONES -> pheromones(player);
            case TENTACLE -> Tentacle.grab(player);
            case DEVOUR -> { if (!HungerBurst.isShaking(player)) Tentacle.devour(player); }
            case BURST -> HungerBurst.start(player);
            case BURST_STOP -> HungerBurst.stop(player);
            case HARPOON -> Harpoon.fire(player);
            case HARPOON_STOP -> Harpoon.stop(player);
            case COCOON -> { if (!HungerBurst.isShaking(player)) Cocoon.close(player); }
            case COCOON_STOP -> Cocoon.open(player);
            case HEARTBEAT -> Heartbeat.pulse(player);
            case SLAM -> GroundSlam.slam(player);
            case MEMORY -> FleshMemory.use(player);
            case OFFSPRING -> Offspring.use(player);
            case MANDARA -> {
                if (Mandara.isOpen(player)) Mandara.command(player);
                else Mandara.start(player);
            }
            case MANDARA_STOP -> Mandara.stop(player);
            case ORE_HAND -> OreSense.toggle(player);
            case ORE_TOUCH -> OreSense.touch(player);
            case DEVOUR_STOP -> Tentacle.letGo(player);
        }
    }

    public static boolean isReady(ServerPlayer player, Mutation mutation) {
        return Mutations.has(player, mutation)
                && Mutations.state(player).remaining(mutation.id, player.level().getGameTime()) == 0;
    }

    /** Starts the cooldown and adds the overload every active ability costs. */
    public static void spend(ServerPlayer player, Mutation mutation, int cooldown) {
        startCooldown(player, mutation, cooldown);
        Symbiosis.addOverload(player, MutationConfig.OVERLOAD_PER_ABILITY.get());
    }

    public static void startCooldown(ServerPlayer player, Mutation mutation, int cooldown) {
        Mutations.setState(player, Mutations.state(player).withReadyAt(mutation.id, player.level().getGameTime() + cooldown));
    }

    public static boolean dash(ServerPlayer player, int forward, int left) {
        if (!isReady(player, Mutation.SPORE_DASH) || !player.onGround() || player.isPassenger()) return false;
        forward = Integer.signum(forward);
        left = Integer.signum(left);
        if (forward == 0 && left == 0) forward = 1;
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 direction = new Vec3(-Mth.sin(yaw) * forward + Mth.cos(yaw) * left, 0,
                Mth.cos(yaw) * forward + Mth.sin(yaw) * left).normalize();
        // A little lift, otherwise ground friction eats the dash at once
        push(player, direction.scale(MutationConfig.DASH_STRENGTH.get()).add(0, 0.2, 0));
        spend(player, Mutation.SPORE_DASH, MutationConfig.DASH_COOLDOWN.get());
        spores(player, 20);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1, 0.8F);
        return true;
    }

    public static boolean wingBurst(ServerPlayer player) {
        if (!isReady(player, Mutation.WINGS) || player.onGround() || player.isPassenger() || player.isInWater()
                || player.getAbilities().flying) return false;
        int food = player.getAbilities().instabuild ? 0 : MutationConfig.WINGS_FOOD.get();
        if (player.getFoodData().getFoodLevel() < food) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.wings.hungry"), true);
            return false;
        }
        player.getFoodData().setFoodLevel(player.getFoodData().getFoodLevel() - food);
        push(player, player.getLookAngle().scale(MutationConfig.WINGS_FORWARD.get()).add(0, MutationConfig.WINGS_UP.get(), 0));
        player.resetFallDistance();
        player.tryToStartFallFlying();
        spend(player, Mutation.WINGS, MutationConfig.WINGS_COOLDOWN.get());
        spores(player, 30);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.8F, 1.4F);
        return true;
    }

    public static boolean pheromones(ServerPlayer player) {
        if (!isReady(player, Mutation.PHEROMONES)) return false;
        int duration = MutationConfig.PHEROMONES_DURATION.get();
        spend(player, Mutation.PHEROMONES, Math.max(duration, MutationConfig.PHEROMONES_COOLDOWN.get()));
        Mutations.setState(player, Mutations.state(player).withReadyAt(PHEROMONES_ACTIVE, player.level().getGameTime() + duration));
        // Mobs that only came because of the doubled range lose interest
        for (UtilityEntity mob : player.serverLevel().getEntitiesOfClass(UtilityEntity.class, player.getBoundingBox().inflate(96),
                mob -> mob.getTarget() == player)) {
            if (mob.getAttribute(Attributes.FOLLOW_RANGE) == null
                    || mob.distanceTo(player) > mob.getAttributeValue(Attributes.FOLLOW_RANGE)) mob.setTarget(null);
        }
        spores(player, 40);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 1, 0.6F);
        player.displayClientMessage(Component.translatable("message.sporeaddon.pheromones", duration / 20), true);
        return true;
    }

    private static void push(ServerPlayer player, Vec3 motion) {
        player.setDeltaMovement(motion);
        // The client moves its own player, this sends the new speed to it
        player.hurtMarked = true;
    }

    static void spores(ServerPlayer player, int count) {
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY(0.5), player.getZ(), count, 0.5, 0.6, 0.5, 0.05);
    }
}
