package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

import java.util.List;

/**
 * Keeps the chunk under one entity ticking, also after a restart, so that running away does not freeze the hunt and
 * a nest is always finished. The entity has to be known to {@link ControlData}, or the ticket is dropped on load.
 */
final class ChunkHold {
    private static final TicketController CONTROLLER = new TicketController(
            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "control"), (level, tickets) -> {
                ControlData data = ControlData.get(level.getServer());
                for (var owner : List.copyOf(tickets.getEntityTickets().keySet())) {
                    if (!data.isKnown(owner)) tickets.removeAllTickets(owner);
                }
            });
    private static final String KEY = "held_chunk";

    private final Entity entity;
    private Long held;

    ChunkHold(Entity entity) { this.entity = entity; }

    static void register(RegisterTicketControllersEvent event) { event.register(CONTROLLER); }

    /** Call every tick: follows the entity from chunk to chunk. */
    void update() {
        long current = entity.chunkPosition().toLong();
        if (held != null && held == current) return;
        force(current, true);
        if (held != null) force(held, false);
        held = current;
    }

    void release() {
        if (held == null) return;
        force(held, false);
        held = null;
    }

    private void force(long chunk, boolean add) {
        CONTROLLER.forceChunk((ServerLevel) entity.level(), entity.getUUID(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk), add, true);
    }

    void save(CompoundTag tag) {
        if (held != null) tag.putLong(KEY, held);
    }

    void load(CompoundTag tag) {
        held = tag.contains(KEY, Tag.TAG_LONG) ? tag.getLong(KEY) : null;
    }
}
