package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** A beat of the fungal heart that runs through the walls and shows who is behind them. The client does the showing. */
public final class Heartbeat {
    private Heartbeat() {}

    public static double radius(int level) { return SkillConfig.grow(SkillConfig.HEARTBEAT_RADIUS, SkillConfig.HEARTBEAT_RADIUS_PER_LEVEL, level); }

    public static int ticks(int level) { return SkillConfig.HEARTBEAT_TIME.get() + SkillConfig.HEARTBEAT_TIME_PER_LEVEL.get() * Math.max(0, level - 1); }

    public static boolean pulse(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.HEARTBEAT)) return false;
        player.causeFoodExhaustion(SkillConfig.HEARTBEAT_EXHAUSTION.get().floatValue());
        MutationAbilities.spend(player, Mutation.HEARTBEAT, SkillConfig.HEARTBEAT_COOLDOWN.get());
        SkillEffect.show(player, SkillEffect.Kind.HEARTBEAT, ticks(Mutations.level(player, Mutation.HEARTBEAT)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.5F, 0.6F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1, 0.5F);
        return true;
    }

    /** Whether the player could eat or absorb it right now if it were in reach. Works on both sides. */
    public static boolean isPrey(Player player, Entity entity) {
        if (!(entity instanceof Mob mob)) return false;
        return Mutations.has(player, Mutation.DEVOURER) && Devourer.isEdible(mob) && Devourer.isWeakEnough(player, mob)
                || Mutations.has(player, Mutation.TENTACLE) && Tentacle.canAbsorb(player, mob);
    }
}
