package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ControlEvents {
    private ControlEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % 20 != 0) return;
        if (player.isAlive() && !player.isCreative() && !player.isSpectator()) LossOfControl.check(player);
    }

    /** Last, so that a cancelled death does not count. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LossOfControl.onPlayerDeath(player, event.getSource().getEntity());
    }

    /** Spore mobs take the doppelganger and the heart for their own. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        var target = event.getNewAboutToBeSetTarget();
        if ((target instanceof AlphaDoppelganger || target instanceof SuperNestHeart) && SporeMobs.isSpore(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) { GlobalEvolution.tick(event.getServer()); }
}
