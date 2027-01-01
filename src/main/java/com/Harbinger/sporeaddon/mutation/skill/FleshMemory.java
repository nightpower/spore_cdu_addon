package com.Harbinger.sporeaddon.mutation.skill;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class FleshMemory {
    private FleshMemory() {}

    public static void remember(ServerPlayer player, LivingEntity eaten) {}

    public static boolean use(ServerPlayer player) { return false; }
}
