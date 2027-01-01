package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/** How fast the fungal heart of every player beats: faster near enemies and during a burst. It speeds up without skipping a beat. */
final class HeartPace {
    private static final float FASTEST = 2.3F, BURST = 2.4F;
    /** Of {@link MutationLayer#heartbeat}. */
    private static final float PERIOD = 34;
    private static final int LOOK_EVERY = 10;

    private static final class Pace {
        float phase, rate = 1, wanted = 1;
    }

    private static final Map<Integer, Pace> PACES = new HashMap<>();

    private HeartPace() {}

    static void clear() { PACES.clear(); }

    static void tick(ClientLevel level) {
        PACES.keySet().removeIf(id -> level.getEntity(id) == null);
        for (Player player : level.players()) {
            if (!Mutations.has(player, Mutation.CHITIN)) continue;
            Pace pace = PACES.computeIfAbsent(player.getId(), id -> new Pace());
            if ((player.tickCount + player.getId()) % LOOK_EVERY == 0) pace.wanted = wanted(level, player);
            pace.phase = (pace.phase + pace.rate) % PERIOD;
            pace.rate += ((BurstGrowth.isOut(player) ? BURST : pace.wanted) - pace.rate) * 0.08F;
        }
    }

    private static float wanted(ClientLevel level, Player player) {
        double radius = SkillConfig.HEARTBEAT_DANGER_RADIUS.get();
        if (radius <= 0 || !Mutations.has(player, Mutation.HEARTBEAT)) return 1;
        double nearest = radius;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius), mob -> mob.isAlive() && (mob instanceof Enemy || SporeMobs.isSpore(mob)))) {
            nearest = Math.min(nearest, mob.distanceTo(player));
        }
        // Already clearly faster at the edge
        return nearest >= radius ? 1 : Mth.lerp((float) (1 - nearest / radius), 1.35F, FASTEST);
    }

    /** What to give {@link MutationLayer#heartbeat}. {@code age} is that of the player with the partial tick. */
    static float time(Player player, float age) {
        Pace pace = PACES.get(player.getId());
        return pace == null ? age : pace.phase + pace.rate * Mth.clamp(age - player.tickCount, 0, 1);
    }
}
