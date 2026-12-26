package com.Harbinger.sporeaddon.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Rooms that working spore filters keep clean. Machines and cargo in them do not get infected. */
public final class CleanAir {
    /** A block entity that cleans the air around it. */
    public interface Source {
        /** Whether it works right now and its air reaches this position. */
        boolean cleans(BlockPos pos);
    }

    private static final Map<ServerLevel, Set<Source>> SOURCES = new WeakHashMap<>();

    private CleanAir() {}

    public static <T extends BlockEntity & Source> void add(ServerLevel level, T source) {
        SOURCES.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(source);
    }

    public static <T extends BlockEntity & Source> void remove(ServerLevel level, T source) {
        Set<Source> sources = SOURCES.get(level);
        if (sources != null) sources.remove(source);
    }

    public static boolean covers(ServerLevel level, BlockPos pos) {
        Set<Source> sources = SOURCES.get(level);
        if (sources == null || sources.isEmpty()) return false;
        sources.removeIf(source -> ((BlockEntity) source).isRemoved());
        for (Source source : sources) {
            if (source.cleans(pos)) return true;
        }
        return false;
    }
}
