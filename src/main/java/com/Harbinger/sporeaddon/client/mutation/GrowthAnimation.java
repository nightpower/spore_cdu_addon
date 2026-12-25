package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** How far the cleaver has grown and the wings have opened, 0 to 1 per player. */
final class GrowthAnimation {
    private static final float CLEAVER_STEP = 1 / 7F;
    private static final float WING_STEP = 1 / 6F;

    private static final class Progress {
        float cleaver, cleaverBefore, wings, wingsBefore;
    }

    private static final Map<Player, Progress> PLAYERS = new WeakHashMap<>();

    private GrowthAnimation() {}

    static void tick(ClientLevel level) {
        for (Player player : level.players()) {
            Progress progress = PLAYERS.computeIfAbsent(player, key -> new Progress());
            progress.cleaverBefore = progress.cleaver;
            progress.cleaver = Mth.approach(progress.cleaver, Mutations.isCleaverOut(player) ? 1 : 0, CLEAVER_STEP);
            progress.wingsBefore = progress.wings;
            progress.wings = Mth.approach(progress.wings, player.isFallFlying() ? 1 : 0, WING_STEP);
        }
    }

    static float cleaver(Player player, float partialTick) {
        Progress progress = PLAYERS.get(player);
        // An item needs the hand at once, the blade does not get to shrink around it
        if (progress == null || !player.getMainHandItem().isEmpty()) return 0;
        return Mth.lerp(partialTick, progress.cleaverBefore, progress.cleaver);
    }

    static float wings(Player player, float partialTick) {
        Progress progress = PLAYERS.get(player);
        return progress == null ? 0 : Mth.lerp(partialTick, progress.wingsBefore, progress.wings);
    }
}
