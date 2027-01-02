package com.Harbinger.sporeaddon.mutation.skill;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Keeps the skills that last for a while going. */
public final class SkillEvents {
    private SkillEvents() {}

    public static void tick(ServerPlayer player) {
        Harpoon.tick(player);
        Cocoon.tick(player);
        GroundSlam.tick(player);
        Mandara.tick(player);
    }

    public static void forget(ServerPlayer player) {
        Harpoon.forget(player);
        Cocoon.forget(player);
        GroundSlam.forget(player);
        Mandara.forget(player);
    }

    /** After everyone who lowers or cancels it. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Cocoon.isIn(player)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(Cocoon.absorb(player, event.getAmount()));
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Cocoon.isIn(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) { if (Cocoon.isIn(event.getEntity())) event.setCanceled(true); }
}
