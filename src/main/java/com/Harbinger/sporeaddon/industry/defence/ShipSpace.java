package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.core.Position;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Optional access to Sable without a compile-time dependency. The blocks of a flying ship stand in a far-away plot,
 * this finds out where they are seen.
 */
public final class ShipSpace {
    private static boolean initialised = false;
    @Nullable
    private static Object companion;
    private static Method project, isPlot, containing, logicalPose, lastPose, renderPose, outOfShip, intoShip;
    private static Class<?> clientShip;

    private ShipSpace() {}

    /** The place in the world, or the same place if it is not on a ship. */
    public static Vec3 toWorld(Level level, Vec3 pos) {
        if (!available()) return pos;
        try {
            return project.invoke(companion, level, pos) instanceof Vec3 seen ? seen : pos;
        } catch (ReflectiveOperationException e) {
            SporeAddon.LOGGER.error("Sable could not tell where a ship is, positions on ships are ignored from now on", e);
            companion = null;
            return pos;
        }
    }

    /** Whether the blocks of ships stand there, also if that ship is gone. */
    public static boolean isPlot(Level level, Vec3 pos) { return available() && Boolean.TRUE.equals(call(isPlot, companion, level, pos)); }

    /** Whether the ship that had this place has fallen apart, was taken down or is not loaded. */
    public static boolean isLost(Level level, Vec3 pos) { return isPlot(level, pos) && call(containing, companion, level, pos) == null; }

    /** The other way round: a place in the world as the ship that holds the anchor sees it. Null if there is no such ship. */
    @Nullable
    public static Vec3 toShip(Level level, Vec3 anchor, Vec3 pos) {
        Object ship = available() ? call(containing, companion, level, anchor) : null;
        return ship == null ? null : (Vec3) call(intoShip, call(logicalPose, ship), pos);
    }

    /** How far the ship has moved that place during the last tick, turning included. */
    public static Vec3 speed(Level level, Vec3 pos) {
        Object ship = available() ? call(containing, companion, level, pos) : null;
        if (ship == null) return Vec3.ZERO;
        return call(outOfShip, call(logicalPose, ship), pos) instanceof Vec3 now && call(outOfShip, call(lastPose, ship), pos) instanceof Vec3 before
                ? now.subtract(before) : Vec3.ZERO;
    }

    /** Like toWorld, but where the ship is drawn between two ticks. Only for the client. */
    public static Vec3 toScreen(Level level, Vec3 pos, float partialTick) {
        Object ship = available() ? call(containing, companion, level, pos) : null;
        if (!clientShip(ship)) return toWorld(level, pos);
        return call(outOfShip, call(renderPose, ship, partialTick), pos) instanceof Vec3 seen ? seen : toWorld(level, pos);
    }

    private static boolean clientShip(@Nullable Object ship) { return ship != null && clientShip.isInstance(ship); }

    @Nullable
    private static Object call(Method method, @Nullable Object on, Object... with) {
        if (on == null) return null;
        try {
            return method.invoke(on, with);
        } catch (ReflectiveOperationException e) {
            SporeAddon.LOGGER.error("Sable did not answer, ships are ignored from now on", e);
            companion = null;
            return null;
        }
    }

    public static boolean available() {
        if (!initialised) {
            initialised = true;
            if (ModList.get().isLoaded("sable")) {
                try {
                    Class<?> type = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
                    project = type.getMethod("projectOutOfSubLevel", Level.class, Vec3.class);
                    isPlot = type.getMethod("isInPlotGrid", Level.class, Position.class);
                    containing = type.getMethod("getContaining", Level.class, Position.class);
                    Class<?> pose = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc");
                    outOfShip = pose.getMethod("transformPosition", Vec3.class);
                    intoShip = pose.getMethod("transformPositionInverse", Vec3.class);
                    logicalPose = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess").getMethod("logicalPose");
                    lastPose = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess").getMethod("lastPose");
                    clientShip = Class.forName("dev.ryanhcode.sable.companion.ClientSubLevelAccess");
                    renderPose = clientShip.getMethod("renderPose", float.class);
                    companion = type.getField("INSTANCE").get(null);
                } catch (ReflectiveOperationException e) {
                    SporeAddon.LOGGER.error("Sable is installed but its classes were not recognised", e);
                }
            }
        }
        return companion != null;
    }
}
