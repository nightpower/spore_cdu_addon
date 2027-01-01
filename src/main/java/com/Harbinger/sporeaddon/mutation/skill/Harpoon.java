package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.industry.defence.ShipSpace;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** A tentacle that hooks into a block and pulls the player there, or pulls a small mob to the player. */
public final class Harpoon {
    private static final int LONGEST = 50;
    /** Close enough to let go. */
    public static final double ARRIVED = 1.7;
    /** The client climbs over the edge and then says that it is there. Only if it never does, the server lets go after that many ticks. */
    public static final int WAIT = 8;

    private static final class Hook {
        /** In the coordinates of the block: on a flying ship that is far away from where it is seen. */
        final Vec3 anchor;
        @Nullable
        final LivingEntity target;
        final boolean pullsTarget;
        int left = LONGEST, near;

        Hook(Vec3 anchor, @Nullable LivingEntity target, boolean pullsTarget) {
            this.anchor = anchor;
            this.target = target;
            this.pullsTarget = pullsTarget;
        }
    }

    private static final Map<ServerPlayer, Hook> HOOKS = new WeakHashMap<>();

    private Harpoon() {}

    public static double range(int level) { return SkillConfig.grow(SkillConfig.HARPOON_RANGE, SkillConfig.HARPOON_RANGE_PER_LEVEL, level); }

    public static boolean isLight(LivingEntity mob) {
        return mob instanceof Mob && mob.getBbWidth() * mob.getBbHeight() <= SkillConfig.HARPOON_LIGHT.get() && !SporeMobs.isBoss(mob)
                && (mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE) == null || mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.8);
    }

    public static boolean fire(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.HARPOON) || HOOKS.containsKey(player) || player.isPassenger()) return false;
        double range = range(Mutations.level(player, Mutation.HARPOON));
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean block = wall.getType() != HitResult.Type.MISS;
        Vec3 seen = block ? ShipSpace.toWorld(player.level(), wall.getLocation()) : end;
        // Whatever moved the hit away, nobody is pulled across the world
        if (seen.distanceTo(eye) > range + 2) block = false;
        else end = seen;
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> entity instanceof LivingEntity living && living.isAlive() && living.isPickable() && !living.isSpectator()
                        && !(living instanceof ArmorStand), range * range);

        Hook hook = null;
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            boolean friend = target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID());
            if (!friend && !CommonHooks.onPlayerAttackTarget(player, target)) return false;
            hook = new Hook(hit.getLocation(), target, isLight(target));
            if (!friend && target instanceof Mob) target.hurt(player.damageSources().playerAttack(player), SkillConfig.HARPOON_DAMAGE.get().floatValue());
        } else if (block) {
            hook = new Hook(wall.getLocation(), null, false);
        }
        if (hook == null) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.harpoon.miss"), true);
            MutationAbilities.startCooldown(player, Mutation.HARPOON, 10);
            return false;
        }
        HOOKS.put(player, hook);
        player.causeFoodExhaustion(SkillConfig.HARPOON_EXHAUSTION.get().floatValue());
        MutationAbilities.spend(player, Mutation.HARPOON, SkillConfig.HARPOON_COOLDOWN.get());
        SkillEffect.show(player, SkillEffect.Kind.HARPOON, hook.target == null ? -1 : hook.target.getId(), hook.anchor, hook.pullsTarget ? 1 : 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1, 0.5F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1, 0.5F);
        return true;
    }

    public static boolean isHooked(ServerPlayer player) { return HOOKS.containsKey(player); }

    public static void stop(ServerPlayer player) {
        if (HOOKS.remove(player) != null) SkillEffect.show(player, SkillEffect.Kind.HARPOON_END, 0);
    }

    static void forget(ServerPlayer player) { HOOKS.remove(player); }

    static void tick(ServerPlayer player) {
        Hook hook = HOOKS.get(player);
        if (hook == null) return;
        boolean lost = hook.target != null && (!hook.target.isAlive() || hook.target.level() != player.level());
        lost |= hook.target == null && ShipSpace.isLost(player.level(), hook.anchor);
        if (--hook.left <= 0 || lost || !player.isAlive() || player.isPassenger() || !Mutations.has(player, Mutation.HARPOON)) {
            stop(player);
            return;
        }
        Vec3 middle = player.getBoundingBox().getCenter();
        if (hook.pullsTarget) {
            Vec3 way = middle.subtract(hook.target.getBoundingBox().getCenter());
            if (way.length() < ARRIVED + hook.target.getBbWidth() / 2) {
                stop(player);
                return;
            }
            hook.target.setDeltaMovement(pull(way, SkillConfig.HARPOON_SPEED.get()).add(0, 0.08, 0));
            hook.target.hurtMarked = true;
            hook.target.resetFallDistance();
            return;
        }
        // The client moves its own player, here only the fall is taken away
        player.resetFallDistance();
        Vec3 anchor = hook.target != null ? hook.target.getBoundingBox().getCenter() : ShipSpace.toWorld(player.level(), hook.anchor);
        if (middle.distanceTo(anchor) < ARRIVED && (hook.target != null || ++hook.near > WAIT)) stop(player);
    }

    /** Speed along the tentacle, slower at the very end. */
    public static Vec3 pull(Vec3 way, double speed) {
        double length = way.length();
        return length < 1.0E-4 ? Vec3.ZERO : way.scale(Math.min(speed, 0.25 + length * 0.3) / length);
    }
}
