package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.devourer.DevourerState;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Small fighters torn from the player's own flesh. They are paid for with the hunger bar and can be taken in again. */
public final class Offspring {
    private static final double REACH = 4;

    private Offspring() {}

    /** How many may live at once. */
    public static int limit(int level) { return level; }

    public static boolean use(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.OFFSPRING) || !Mutations.has(player, Mutation.DEVOURER)) return false;
        OffspringEntity own = lookedAt(player);
        if (own != null) {
            takeIn(player, own);
            return true;
        }
        if (!MutationAbilities.isReady(player, Mutation.OFFSPRING)) return false;
        int level = Mutations.level(player, Mutation.OFFSPRING);
        if (of(player).size() >= limit(level)) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.offspring.limit"), true);
            return false;
        }
        DevourerState state = Devourer.get(player);
        double left = state.hunger() - SkillConfig.OFFSPRING_COST.get();
        // At zero the hunger would take the player over
        if (left < 0.01) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.offspring.hungry"), true);
            return false;
        }
        OffspringEntity child = AddonEntities.OFFSPRING.get().create(player.level());
        if (child == null) return false;
        Vec3 look = player.getLookAngle();
        child.moveTo(player.getX(), player.getY(0.55), player.getZ(), player.getYRot(), 0);
        child.born(player, level);
        child.setDeltaMovement(look.x * 0.45, 0.28, look.z * 0.45);
        if (!player.level().addFreshEntity(child)) return false;

        Devourer.set(player, state.withHunger(left));
        Devourer.sync(player);
        MutationAbilities.spend(player, Mutation.OFFSPRING, SkillConfig.OFFSPRING_COOLDOWN.get());
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY(0.6), player.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 1.2F, 0.5F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.5F, 0.6F);
        return true;
    }

    /** All that live in the world the player is in. */
    public static List<? extends OffspringEntity> of(ServerPlayer player) {
        return player.serverLevel().getEntities(AddonEntities.OFFSPRING.get(), child -> child.isAlive() && child.isOwnedBy(player));
    }

    @Nullable
    private static OffspringEntity lookedAt(Player player) {
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(REACH));
        HitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> entity instanceof OffspringEntity child && child.isAlive() && child.isOwnedBy(player), 0.3F);
        return hit != null && hit.getEntity() instanceof OffspringEntity child ? child : null;
    }

    private static void takeIn(ServerPlayer player, OffspringEntity child) {
        double share = Math.min(1, child.getHealth() / child.getMaxHealth());
        DevourerState state = Devourer.get(player);
        Devourer.set(player, state.withHunger(state.hunger() + SkillConfig.OFFSPRING_COST.get() * SkillConfig.OFFSPRING_RETURN.get() * share));
        Devourer.sync(player);
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, child.getX(), child.getY(0.5), child.getZ(), 15, 0.2, 0.2, 0.2, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1, 0.5F);
        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1, 0.6F);
        child.discard();
    }
}
