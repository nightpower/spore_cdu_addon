package com.Harbinger.sporeaddon.client.mutation;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/** Shows the absorbing player from outside and gives the view back afterwards. */
final class TentacleCamera {
    /** From behind, the back of the player hides everything that comes out of the chest. */
    private static final CameraType SIDE = CameraType.THIRD_PERSON_FRONT;
    /** Straight from the front the mob would hide the player, so the camera stands to the side and far enough to show both. */
    private static final float TURN = -65;
    private static final float PITCH = 12;
    private static final float DISTANCE = 6.5F, BURST_DISTANCE = 12;

    /** The view to give back. Null while the camera is the player's own. */
    @Nullable
    private static CameraType before;

    private TentacleCamera() {}

    static void start(Minecraft minecraft) {
        CameraType current = minecraft.options.getCameraType();
        // Whoever already looks from outside sees the tentacles and keeps the side they chose
        if (before != null || !current.isFirstPerson() || !MutationClientConfig.ABSORB_CAMERA.get()) return;
        before = current;
        set(minecraft, SIDE);
    }

    static void tick(Minecraft minecraft, boolean absorbing) {
        if (before == null) return;
        // Changed by the player in the meantime, so it stays the way they want it
        if (minecraft.options.getCameraType() != SIDE) {
            before = null;
        } else if (!absorbing) {
            set(minecraft, before);
            before = null;
        }
    }

    static void distance(CalculateDetachedCameraDistanceEvent event) {
        if (before == null) return;
        var player = Minecraft.getInstance().player;
        event.setDistance(Math.max(event.getDistance(), player != null && TentacleRenderer.isBursting(player) ? BURST_DISTANCE : DISTANCE));
    }

    static void angles(ViewportEvent.ComputeCameraAngles event) {
        if (before == null) return;
        event.setYaw(event.getYaw() + TURN);
        // The front view turns the pitch over
        event.setPitch(-PITCH);
    }

    /** The same steps as the vanilla perspective key. */
    private static void set(Minecraft minecraft, CameraType type) {
        minecraft.options.setCameraType(type);
        minecraft.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? minecraft.getCameraEntity() : null);
        minecraft.levelRenderer.needsUpdate();
    }
}
