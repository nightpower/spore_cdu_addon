package com.Harbinger.sporeaddon.compat;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Optional access to Create: Radars without a compile-time dependency. */
public final class CreateRadarCompat {
    private static final int NEARBY_RADIUS = 3;
    private static final String BASE = "com.happysg.radar.block.";

    private static boolean initialised = false;
    private static boolean available = false;

    private static Class<?> radarType;
    private static Class<?> bearingType;
    private static Class<?> dataLinkType;
    private static Class<?> filtererType;
    private static Method globalAngle;
    private static Method range;
    private static Method linkTarget;
    private static Method networkData;
    private static Method networkGroup;
    private static Field groupRadar;
    @Nullable
    private static Field groupRadars; // only since Create: Radars 5, where a network may have several radars

    private CreateRadarCompat() {}

    public static boolean isAvailable() {
        return available();
    }

    public static boolean isRadar(@Nullable BlockEntity blockEntity) {
        return available() && radarType.isInstance(blockEntity);
    }

    public static float angle(BlockEntity radar) {
        return call(globalAngle, radar) instanceof Float value ? value : 0;
    }

    public static float range(BlockEntity radar) {
        return call(range, radar) instanceof Float value ? value : 0;
    }

    /** Finds a radar next to the block, or the one an adjacent Data Link leads to. */
    @Nullable
    public static BlockPos findRadar(ServerLevel level, BlockPos pos) {
        if (!available()) return null;

        for (BlockPos candidate : BlockPos.betweenClosed(
                pos.offset(-NEARBY_RADIUS, -NEARBY_RADIUS, -NEARBY_RADIUS),
                pos.offset(NEARBY_RADIUS, NEARBY_RADIUS, NEARBY_RADIUS))) {
            if (level.isLoaded(candidate) && bearingType.isInstance(level.getBlockEntity(candidate))) return candidate.immutable();
        }

        for (Direction direction : Direction.values()) {
            BlockEntity link = level.getBlockEntity(pos.relative(direction));
            if (!dataLinkType.isInstance(link)) continue;
            if (!(call(linkTarget, link) instanceof BlockPos target) || !level.isLoaded(target)) continue;

            BlockEntity linked = level.getBlockEntity(target);
            if (radarType.isInstance(linked)) return target;
            if (filtererType.isInstance(linked)) {
                BlockPos radar = radarOfNetwork(level, target);
                if (radar != null && level.isLoaded(radar) && isRadar(level.getBlockEntity(radar))) return radar;
            }
        }
        return null;
    }

    /** A network filterer is not a radar itself, its network knows where the radar stands. */
    @Nullable
    private static BlockPos radarOfNetwork(ServerLevel level, BlockPos filterer) {
        Object group = call(networkGroup, call(networkData, null, level), level.dimension(), filterer);
        if (group == null) return null;
        try {
            if (groupRadar.get(group) instanceof BlockPos main) return main;
            if (groupRadars != null && groupRadars.get(group) instanceof Iterable<?> radars) {
                for (Object radar : radars) {
                    if (radar instanceof BlockPos position) return position;
                }
            }
            return null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @Nullable
    private static Object call(Method method, @Nullable Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            available = false;
            SporeAddon.LOGGER.error("Create: Radars integration failed and is now off", e);
            return null;
        }
    }

    private static boolean available() {
        if (!initialised) {
            initialised = true;
            if (ModList.get().isLoaded("create_radar")) {
                try {
                    radarType = Class.forName(BASE + "radar.behavior.IRadar");
                    bearingType = Class.forName(BASE + "radar.bearing.RadarBearingBlockEntity");
                    dataLinkType = Class.forName(BASE + "datalink.DataLinkBlockEntity");
                    filtererType = Class.forName(BASE + "controller.networkcontroller.NetworkFiltererBlockEntity");
                    Class<?> networks = Class.forName(BASE + "behavior.networks.NetworkData");
                    globalAngle = radarType.getMethod("getGlobalAngle");
                    range = radarType.getMethod("getRange");
                    linkTarget = dataLinkType.getMethod("getTargetPosition");
                    networkData = networks.getMethod("get", ServerLevel.class);
                    networkGroup = networks.getMethod("getGroup", ResourceKey.class, BlockPos.class);
                    groupRadar = networkGroup.getReturnType().getField("radarPos");
                    try {
                        groupRadars = networkGroup.getReturnType().getField("radarEndpoints");
                    } catch (NoSuchFieldException ignored) {
                        groupRadars = null;
                    }
                    available = true;
                } catch (ReflectiveOperationException e) {
                    SporeAddon.LOGGER.error("Create: Radars is installed but its classes were not recognised", e);
                }
            }
        }
        return available;
    }
}
