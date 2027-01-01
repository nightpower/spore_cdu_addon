package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.devourer.HungerBurst;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.Map;
import java.util.WeakHashMap;

/** The chitin closes around the player. It takes nearly all damage and gives it back with the scutes that fly off in the end. */
public final class Cocoon {
    /** Opened without a scratch the shell simply folds away again. */
    private static final int SHORT_COOLDOWN = 60;

    private static final class Shell {
        int left;
        float stored;

        Shell(int left) { this.left = left; }
    }

    private static final Map<ServerPlayer, Shell> SHELLS = new WeakHashMap<>();

    private Cocoon() {}

    public static double absorbs(int level) {
        return Math.min(1, SkillConfig.grow(SkillConfig.COCOON_ABSORB, SkillConfig.COCOON_ABSORB_PER_LEVEL, level));
    }

    /** What the scutes do after that much damage. */
    public static double damage(int level, double stored) {
        return Math.min(SkillConfig.COCOON_MAX_DAMAGE.get() * level, SkillConfig.COCOON_BASE_DAMAGE.get() + stored * SkillConfig.COCOON_RETURN.get());
    }

    public static boolean isIn(Player player) { return player instanceof ServerPlayer server && SHELLS.containsKey(server); }

    public static boolean close(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.COCOON) || SHELLS.containsKey(player) || player.isPassenger()) return false;
        if (!Mutations.has(player, Mutation.CHITIN)) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.cocoon.no_chitin"), true);
            return false;
        }
        SHELLS.put(player, new Shell(SkillConfig.COCOON_TIME.get()));
        player.stopUsingItem();
        SkillEffect.show(player, SkillEffect.Kind.COCOON, SkillConfig.COCOON_TIME.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.SHULKER_CLOSE, SoundSource.PLAYERS, 1.5F, 0.6F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 1.5F, 0.6F);
        return true;
    }

    /** Takes the damage into the shell and returns what still reaches the player. */
    public static float absorb(ServerPlayer player, float amount) {
        Shell shell = SHELLS.get(player);
        if (shell == null || amount <= 0) return amount;
        int level = Mutations.level(player, Mutation.COCOON);
        float taken = (float) (amount * absorbs(level));
        shell.stored += taken;
        SkillEffect.show(player, SkillEffect.Kind.COCOON_HIT,
                (int) Math.min(100, 100 * damage(level, shell.stored) / Math.max(1, SkillConfig.COCOON_MAX_DAMAGE.get() * level)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 0.6F);
        return amount - taken;
    }

    static void tick(ServerPlayer player) {
        Shell shell = SHELLS.get(player);
        if (shell == null) return;
        if (!player.isAlive() || !Mutations.has(player, Mutation.COCOON) || !Mutations.has(player, Mutation.CHITIN)) {
            SHELLS.remove(player);
            SkillEffect.show(player, SkillEffect.Kind.COCOON_END, 0);
        } else if (--shell.left <= 0) {
            open(player);
        }
    }

    /** Returns how many mobs the scutes have hit, -1 if it just opened. */
    public static int open(ServerPlayer player) {
        Shell shell = SHELLS.remove(player);
        if (shell == null) return -1;
        boolean blast = shell.stored >= 1;
        SkillEffect.show(player, SkillEffect.Kind.COCOON_END, blast ? 1 : 0);
        if (!blast) {
            MutationAbilities.startCooldown(player, Mutation.COCOON, SHORT_COOLDOWN);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SHULKER_OPEN, SoundSource.PLAYERS, 1, 0.6F);
            return -1;
        }
        MutationAbilities.spend(player, Mutation.COCOON, SkillConfig.COCOON_COOLDOWN.get());
        int level = Mutations.level(player, Mutation.COCOON);
        double radius = SkillConfig.COCOON_RADIUS.get() + level - 1;
        float damage = (float) damage(level, shell.stored);
        ServerLevel world = player.serverLevel();
        int hits = 0;
        for (Mob mob : world.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius), mob -> mob.isAlive()
                && mob.distanceTo(player) <= radius && player.hasLineOfSight(mob) && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null))) {
            if (!CommonHooks.onPlayerAttackTarget(player, mob)) continue;
            if (mob.hurt(player.damageSources().thorns(player), damage)) hits++;
            Vec3 away = mob.position().subtract(player.position());
            mob.knockback(1.2, -away.x, -away.z);
        }
        ItemStack spike = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("spore:spine_fragment")));
        if (!spike.isEmpty()) {
            world.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, spike), player.getX(), player.getY(0.5), player.getZ(), 120, 0.3, 0.5, 0.3, 0.55);
        }
        world.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.5F, 0.5F);
        world.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 1.5F, 0.7F);
        HungerBurst.shed(player, SkillConfig.COCOON_SHED_SECONDS.get());
        return hits;
    }

    static void forget(ServerPlayer player) { SHELLS.remove(player); }
}
