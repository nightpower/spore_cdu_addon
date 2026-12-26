package com.Harbinger.sporeaddon.util;

import com.Harbinger.sporeaddon.unknown.FleshChunk;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.unknown.UnknownCreature;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Shared checks and attacks against mobs that come from Fungal Infection: Spore, and against what it makes of other mods' mobs. */
public final class SporeMobs {
    private static final float BOSS_HEALTH = 100.0F;

    private SporeMobs() {}

    public static boolean isSpore(Entity entity) {
        return entity instanceof LivingEntity && (entity instanceof UnknownCreature || entity instanceof FleshChunk || entity instanceof FleshWorm
                || BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("spore"));
    }

    public static boolean isBoss(LivingEntity entity) {
        return entity.getMaxHealth() > BOSS_HEALTH || entity.getTags().contains("boss");
    }

    /** Kills an ordinary Spore mob outright; a boss loses half of its maximum health and is slowed. */
    public static void purge(LivingEntity entity) {
        if (isBoss(entity)) {
            entity.hurt(entity.damageSources().magic(), entity.getMaxHealth() / 2.0F);
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
        } else {
            entity.hurt(entity.damageSources().genericKill(), Float.MAX_VALUE);
        }
    }
}
