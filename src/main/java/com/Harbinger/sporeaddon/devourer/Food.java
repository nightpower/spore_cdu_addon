package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;

/** What a mob is worth to a devourer. */
public enum Food {
    NORMAL, VILLAGER, HOSTILE, ELITE;

    private static final float ELITE_HEALTH = 100;

    public static Food of(Mob mob) {
        if (isHostile(mob)) return MutationEvents.isElite(mob) || mob.getMaxHealth() > ELITE_HEALTH ? ELITE : HOSTILE;
        return mob instanceof AbstractVillager ? VILLAGER : NORMAL;
    }

    static boolean isHostile(Mob mob) { return mob instanceof Enemy || SporeMobs.isSpore(mob); }

    public double satiety() { return DevourerConfig.SATIETY.get(this).get(); }

    public double fury() { return DevourerConfig.FURY.get(this).get(); }
}
