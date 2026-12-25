package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** The absorbing tentacles: grab the mob in front of a player with empty hands, drag it in and turn it into DNA. */
public final class Tentacle {
    private static final class Grab {
        final Mob target;
        int ticksLeft;

        Grab(Mob target, int ticks) {
            this.target = target;
            this.ticksLeft = ticks;
        }
    }

    private static final Map<ServerPlayer, Grab> GRABS = new WeakHashMap<>();

    private Tentacle() {}

    /** The mob the tentacle would take. Runs on both sides: on the client only to decide whether to ask the server. */
    @Nullable
    public static Mob findTarget(Player player) {
        if (!Mutations.has(player, Mutation.TENTACLE) || Mutations.isCleaverOut(player)
                || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return null;
        double range = MutationConfig.TENTACLE_RANGE.get();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        HitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), range * range);
        return hit != null && hit.getEntity() instanceof Mob mob && canAbsorb(player, mob) ? mob : null;
    }

    public static boolean canAbsorb(Player player, Mob mob) {
        if (!mob.isAlive() || mob.isInvulnerable() || mob.getHealth() > MutationConfig.TENTACLE_MAX_HEALTH.get()) return false;
        if (SporeMobs.isBoss(mob) || mob.getType().is(Tags.EntityTypes.BOSSES)) return false;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return mob instanceof Enemy || SporeMobs.isSpore(mob) || player.isShiftKeyDown() || !MutationConfig.TENTACLE_SNEAK_FOR_PEACEFUL.get();
    }

    public static boolean grab(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.TENTACLE) || GRABS.containsKey(player)) return false;
        Mob target = findTarget(player);
        // Lets protection mods forbid it the way they forbid a hit
        if (target == null || !CommonHooks.onPlayerAttackTarget(player, target)) return false;
        int ticks = MutationConfig.TENTACLE_PULL.get();
        GRABS.put(player, new Grab(target, ticks));
        MutationAbilities.spend(player, Mutation.TENTACLE, MutationConfig.TENTACLE_COOLDOWN.get());
        show(player, target, ticks);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1, 0.5F);
        return true;
    }

    static void tick(ServerPlayer player) {
        Grab grab = GRABS.get(player);
        if (grab == null) return;
        Mob target = grab.target;
        double limit = MutationConfig.TENTACLE_RANGE.get() * 2;
        if (!target.isAlive() || !player.isAlive() || target.level() != player.level() || target.distanceToSqr(player) > limit * limit) {
            GRABS.remove(player);
            show(player, target, 0);
            return;
        }
        Vec3 way = player.position().add(0, 0.5, 0).subtract(target.position());
        target.setDeltaMovement(way.scale(1.0 / Math.max(2, grab.ticksLeft)));
        target.hurtMarked = true;
        target.resetFallDistance();
        if (--grab.ticksLeft <= 0) {
            GRABS.remove(player);
            absorb(player, target, player.getRandom());
        }
    }

    private static void show(ServerPlayer player, Mob target, int ticks) {
        if (player.connection == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MutationNetwork.TentacleShot(player.getId(), target.getId(), ticks));
    }

    static void forget(ServerPlayer player) { GRABS.remove(player); }

    /** Removes the mob without loot and rolls the reward. */
    public static void absorb(ServerPlayer player, LivingEntity target, RandomSource random) {
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, target.getX(), target.getY(0.5), target.getZ(), 30, 0.4, 0.5, 0.4, 0.02);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 0.6F);
        target.discard();

        double roll = random.nextDouble();
        double branchChance = MutationConfig.TENTACLE_BRANCH_CHANCE.get();
        if (roll < branchChance) {
            give(player, DnaBranch.ABSORPTION, 1);
        } else if (roll < branchChance + MutationConfig.TENTACLE_DNA_CHANCE.get()) {
            if (Mutations.has(player, Mutation.ABSORPTION_CONTROL)) {
                MutationState state = Mutations.state(player);
                Mutations.setState(player, state.withChoices(state.choices() + 1));
                player.displayClientMessage(Component.translatable("message.sporeaddon.absorbed.choice"), true);
            } else {
                // Absorption is the last branch, the other four come before it
                give(player, DnaBranch.values()[random.nextInt(DnaBranch.values().length - 1)], MutationConfig.TENTACLE_DNA.get());
            }
        }
    }

    private static void give(ServerPlayer player, DnaBranch branch, int amount) {
        SymbiosisData data = Symbiosis.get(player);
        Symbiosis.set(player, data.withDna(branch, data.dna(branch) + amount));
        player.displayClientMessage(Component.translatable("message.sporeaddon.absorbed.dna",
                Component.translatable("branch.sporeaddon." + branch.getSerializedName()), amount), true);
    }
}
