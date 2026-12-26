package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.sporeaddon.SporeAddon;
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
    private static Method project;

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

    public static boolean available() {
        if (!initialised) {
            initialised = true;
            if (ModList.get().isLoaded("sable")) {
                try {
                    Class<?> type = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
                    project = type.getMethod("projectOutOfSubLevel", Level.class, Vec3.class);
                    companion = type.getField("INSTANCE").get(null);
                } catch (ReflectiveOperationException e) {
                    SporeAddon.LOGGER.error("Sable is installed but its classes were not recognised", e);
                }
            }
        }
        return companion != null;
    }
}
