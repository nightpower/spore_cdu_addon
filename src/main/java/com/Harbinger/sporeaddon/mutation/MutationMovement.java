package com.Harbinger.sporeaddon.mutation;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;

/** Movement questions asked by the mixins, on both sides. */
public final class MutationMovement {
    /** The player of this client while the harpoon moves it. */
    @Nullable
    public static Player carried;

    private static final double WALL_DISTANCE = 0.06;

    private MutationMovement() {}

    public static boolean hasWings(Entity entity) {
        return entity instanceof Player player && Mutations.has(player, Mutation.WINGS);
    }

    /** Pushing against a wall climbs it, sneaking next to one in the air holds on to it. */
    public static boolean isClimbing(Player player) {
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger()) return false;
        boolean holding = player.isShiftKeyDown() && !player.onGround();
        // Whoever is pulled does not cling to the wall on the way
        if (player == carried || !player.horizontalCollision && !holding || !Mutations.has(player, Mutation.CLIMBING)) return false;
        return player.horizontalCollision
                || !player.level().noBlockCollision(player, player.getBoundingBox().inflate(WALL_DISTANCE, 0, WALL_DISTANCE));
    }
}
