package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;

/**
 * A mob that looks like a player: it stores their profile (skin), equipment and the mutations they had when it appeared.
 * Skin and mutations are known to the client, so render layers can use {@link #mutations()}. Extend it for any other
 * mob a player turns into; {@link AlphaDoppelganger} only adds the hunt.
 */
public abstract class PlayerCopyMob extends Monster {
    private static final Codec<Map<String, Integer>> MUTATIONS = Codec.unboundedMap(Codec.STRING, Codec.INT);
    private static final EntityDataAccessor<CompoundTag> COPY =
            SynchedEntityData.defineId(PlayerCopyMob.class, EntityDataSerializers.COMPOUND_TAG);

    @Nullable
    private GameProfile profile;
    private Map<String, Integer> mutations = Map.of();
    @Nullable
    private ServerPlayer cachedOwner;

    protected PlayerCopyMob(EntityType<? extends PlayerCopyMob> type, Level level) {
        super(type, level);
    }

    /**
     * Takes over the player's skin, mutations and copies of what they wear and hold.
     *
     * @param dropChance chance for each copied item to drop on death. Leave it at 0 unless the player lost the originals
     */
    public void copyFrom(ServerPlayer player, float dropChance) {
        cachedOwner = player;
        setCopy(player.getGameProfile(), Symbiosis.get(player).mutations());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            setItemSlot(slot, player.getItemBySlot(slot).copy());
            setDropChance(slot, dropChance);
        }
    }

    private void setCopy(GameProfile newProfile, Map<String, Integer> newMutations) {
        CompoundTag tag = new CompoundTag();
        ExtraCodecs.GAME_PROFILE.encodeStart(NbtOps.INSTANCE, newProfile).ifSuccess(value -> tag.put("profile", value));
        MUTATIONS.encodeStart(NbtOps.INSTANCE, newMutations).ifSuccess(value -> tag.put("mutations", value));
        entityData.set(COPY, tag);
    }

    /** The copied player, null until the copy arrives on the client. */
    @Nullable
    public GameProfile profile() { return profile; }

    /** Mutation levels the player had when this mob appeared. */
    public Map<String, Integer> mutations() { return mutations; }

    @Nullable
    public UUID ownerId() { return profile == null ? null : profile.getId(); }

    /** The copied player if they are online, in any dimension. Server only. */
    @Nullable
    public ServerPlayer owner() {
        if (cachedOwner != null && !cachedOwner.isRemoved()) return cachedOwner;
        cachedOwner = ownerId() == null || getServer() == null ? null : getServer().getPlayerList().getPlayer(ownerId());
        return cachedOwner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COPY, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!COPY.equals(key)) return;
        CompoundTag tag = entityData.get(COPY);
        profile = tag.contains("profile")
                ? ExtraCodecs.GAME_PROFILE.parse(NbtOps.INSTANCE, tag.get("profile")).result().orElse(null) : null;
        mutations = tag.contains("mutations")
                ? Map.copyOf(MUTATIONS.parse(NbtOps.INSTANCE, tag.get("mutations")).result().orElse(Map.of())) : Map.of();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("player_copy", entityData.get(COPY).copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("player_copy", Tag.TAG_COMPOUND)) entityData.set(COPY, tag.getCompound("player_copy"));
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean requiresCustomPersistence() { return true; }
}
