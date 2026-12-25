package com.Harbinger.sporeaddon.control;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** World-wide state of this milestone, kept with the overworld: living doppelgangers, nests and the global evolution. */
public final class ControlData extends SavedData {
    private static final String NAME = "sporeaddon_control";
    private static final int ENDLESS = -1;

    /** Player to the doppelganger that hunts them. */
    private final Map<UUID, UUID> hunts = new HashMap<>();
    private final Set<UUID> nests = new HashSet<>();
    /** 0 while there is no evolution, -1 when it never ends. */
    private int evolutionTicks;

    public static ControlData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ControlData::new, ControlData::load), NAME);
    }

    @Nullable
    public UUID hunterOf(UUID player) { return hunts.get(player); }

    public void addHunt(UUID player, UUID doppelganger) {
        hunts.put(player, doppelganger);
        setDirty();
    }

    public void removeHunt(UUID doppelganger) {
        if (hunts.values().removeIf(doppelganger::equals)) setDirty();
    }

    public int nestCount() { return nests.size(); }

    public void addNest(UUID heart) {
        if (nests.add(heart)) setDirty();
    }

    public void removeNest(UUID heart) {
        if (nests.remove(heart)) setDirty();
    }

    /** For records of entities that were lost together with their chunks. */
    void forgetAll() {
        hunts.clear();
        nests.clear();
        setDirty();
    }

    /** Whether an entity still needs the chunk it keeps loaded. */
    boolean isKnown(UUID entity) { return nests.contains(entity) || hunts.containsValue(entity); }

    public boolean isEvolving() { return evolutionTicks != 0; }

    void startEvolution(int ticks) {
        evolutionTicks = ticks > 0 ? ticks : ENDLESS;
        setDirty();
    }

    void stopEvolution() {
        evolutionTicks = 0;
        setDirty();
    }

    void countDownEvolution() {
        if (evolutionTicks > 0) {
            evolutionTicks--;
            setDirty();
        }
    }

    public static ControlData load(CompoundTag tag, HolderLookup.Provider provider) {
        ControlData data = new ControlData();
        for (Tag entry : tag.getList("hunts", Tag.TAG_COMPOUND)) {
            CompoundTag hunt = (CompoundTag) entry;
            data.hunts.put(hunt.getUUID("player"), hunt.getUUID("doppelganger"));
        }
        for (Tag entry : tag.getList("nests", Tag.TAG_INT_ARRAY)) data.nests.add(NbtUtils.loadUUID(entry));
        data.evolutionTicks = tag.getInt("evolution_ticks");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag huntList = new ListTag();
        hunts.forEach((player, doppelganger) -> {
            CompoundTag hunt = new CompoundTag();
            hunt.putUUID("player", player);
            hunt.putUUID("doppelganger", doppelganger);
            huntList.add(hunt);
        });
        tag.put("hunts", huntList);
        ListTag nestList = new ListTag();
        for (UUID nest : nests) nestList.add(NbtUtils.createUUID(nest));
        tag.put("nests", nestList);
        tag.putInt("evolution_ticks", evolutionTicks);
        return tag;
    }
}
