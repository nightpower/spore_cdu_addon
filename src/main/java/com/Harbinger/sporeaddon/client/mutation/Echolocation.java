package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Outlines living things through walls while the player sneaks or after a beat of the fungal heart. Only mobs the server has already sent can show up. */
public final class Echolocation {
    private Echolocation() {}

    public static boolean reveals(Entity entity) {
        Player player = Minecraft.getInstance().player;
        if (player != null && SkillEffects.revealsByHeart(player, entity)) return true;
        if (player == null || entity == player || !player.isShiftKeyDown() || !(entity instanceof LivingEntity) || entity instanceof ArmorStand) return false;
        int radius = MutationConfig.ECHOLOCATION_RADIUS.get();
        return entity.distanceToSqr(player) <= radius * radius && Mutations.has(player, Mutation.ECHOLOCATION);
    }

    /** Red for Spore mobs, orange for other enemies, yellow for the rest, like heat. The wave of the heart has colours of its own. */
    public static int colour(Entity entity) {
        Player player = Minecraft.getInstance().player;
        if (player != null && SkillEffects.revealsByHeart(player, entity)) return SkillEffects.heartColour(player, entity);
        if (SporeMobs.isSpore(entity)) return 0xFF2A2A;
        return entity instanceof Enemy ? 0xFF9A1E : 0xFFF06A;
    }
}
