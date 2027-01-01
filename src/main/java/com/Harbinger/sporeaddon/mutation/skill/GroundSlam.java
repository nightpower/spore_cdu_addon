package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** The cleaver goes into the ground and a row of bone spikes breaks out of it. Blocks stay whole. */
public final class GroundSlam {
    /** Blocks between two spikes, and so the blocks the row advances each tick. */
    public static final double STEP = 1;

    private static final class Wave {
        Vec3 at;
        final Vec3 step;
        final float damage;
        final Set<LivingEntity> hit = new HashSet<>();
        int left;

        Wave(Vec3 at, Vec3 step, float damage, int left) {
            this.at = at;
            this.step = step;
            this.damage = damage;
            this.left = left;
        }
    }

    private static final Map<ServerPlayer, Wave> WAVES = new WeakHashMap<>();

    private GroundSlam() {}

    public static double length(int level) { return SkillConfig.grow(SkillConfig.SLAM_LENGTH, SkillConfig.SLAM_LENGTH_PER_LEVEL, level); }

    public static double share(int level) { return SkillConfig.grow(SkillConfig.SLAM_SHARE, SkillConfig.SLAM_SHARE_PER_LEVEL, level); }

    public static Vec3 direction(float yaw) { return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD)); }

    /** The ground at that place, up to a step higher or a few blocks lower. Null in front of a wall and over a hole. */
    @Nullable
    public static Vec3 ground(Level level, Vec3 near) {
        BlockHitResult hit = level.clip(new ClipContext(near.add(0, 1.3, 0), near.add(0, -3, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : new Vec3(near.x, hit.getLocation().y, near.z);
    }

    public static boolean slam(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.GROUND_SLAM) || WAVES.containsKey(player)) return false;
        if (!Mutations.isCleaverOut(player) || !player.onGround()) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.slam." + (player.onGround() ? "cleaver" : "ground")), true);
            return false;
        }
        int level = Mutations.level(player, Mutation.GROUND_SLAM);
        float yaw = player.getYRot();
        Vec3 way = direction(yaw);
        double damage = Cleaver.damage(Mutations.level(player, Mutation.CLEAVER_ARM), player.getHealth() / player.getMaxHealth()) * share(level);
        WAVES.put(player, new Wave(player.position(), way.scale(STEP), (float) damage, (int) Math.round(length(level) / STEP)));
        player.swing(InteractionHand.MAIN_HAND, true);
        player.causeFoodExhaustion(SkillConfig.SLAM_EXHAUSTION.get().floatValue());
        MutationAbilities.spend(player, Mutation.GROUND_SLAM, SkillConfig.SLAM_COOLDOWN.get());
        SkillEffect.show(player, SkillEffect.Kind.SLAM, (int) Math.round(length(level) * 10), player.position(), Math.round(Mth.wrapDegrees(yaw) * 10));
        player.level().playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5F, 0.7F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.5F, 0.6F);
        return true;
    }

    static void tick(ServerPlayer player) {
        Wave wave = WAVES.get(player);
        if (wave == null) return;
        Vec3 next = ground(player.level(), wave.at.add(wave.step));
        if (next == null || --wave.left < 0 || !player.isAlive()) {
            WAVES.remove(player);
            return;
        }
        wave.at = next;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(next, next.add(0, 2, 0)).inflate(1.1, 0.3, 1.1),
                target -> target instanceof Mob && target.isAlive() && !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null))) {
            if (!wave.hit.add(target) || !CommonHooks.onPlayerAttackTarget(player, target)) continue;
            target.hurt(player.damageSources().playerAttack(player), wave.damage);
            double stands = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE) == null ? 0 : target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double lift = SkillConfig.SLAM_LIFT.get() * Math.max(0, 1 - stands);
            target.setDeltaMovement(wave.step.x * 0.25, Math.max(target.getDeltaMovement().y, lift), wave.step.z * 0.25);
            target.hurtMarked = true;
        }
    }

    static void forget(ServerPlayer player) { WAVES.remove(player); }
}
