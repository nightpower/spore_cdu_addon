package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Keeps Spore mobs out of the world for its first days, so that players have time to prepare. */
public final class InfectionDelay {
    private static final long TICKS_PER_DAY = Level.TICKS_PER_DAY;

    private InfectionDelay() {}

    /** Days are counted as players see them, so sleeping through a night counts too. */
    public static boolean hasStarted(ServerLevel level) {
        return level.getServer().overworld().getDayTime() >= AddonConfig.INFECTION_START_DAY.get() * TICKS_PER_DAY;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        if (!SporeMobs.isSpore(mob) || wasPlacedOnPurpose(mob) || hasStarted(level)) return;
        event.setCanceled(true);
    }

    private static boolean wasPlacedOnPurpose(Mob mob) {
        MobSpawnType type = mob.getSpawnType();
        return type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.COMMAND || type == MobSpawnType.DISPENSER;
    }
}
