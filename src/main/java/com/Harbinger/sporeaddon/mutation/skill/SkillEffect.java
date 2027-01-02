package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.SporeAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server to everyone near: what a skill looks like.
 *
 * @param target the caught mob, or -1
 * @param pos    the anchor of a harpoon as the block sees it, or where a row of spikes starts
 * @param value  ticks, percent or the direction in degrees, see {@link Kind}
 */
public record SkillEffect(Kind kind, int player, int target, Vec3 pos, int value) implements CustomPacketPayload {
    public enum Kind {
        /** Value 1: the mob is pulled to the player, 0: the player is pulled. */
        HARPOON, HARPOON_END,
        COCOON,
        /** Value: how full the shell is, in percent. */
        COCOON_HIT,
        /** Value 1: the scutes fly off, 0: it just opens. */
        COCOON_END,
        /** Value: how long the mobs stay visible. */
        HEARTBEAT,
        /** Value: direction in tenths of a degree. Target: length in tenths of a block. */
        SLAM,
        /** Pos: middle of the touched block. Target: its side. Value: how long the ore stays visible. */
        ORE_TOUCH, ORE_WAVE
    }

    public static final Type<SkillEffect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "skill_effect"));
    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y,
            ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<ByteBuf, SkillEffect> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Kind.values()[Math.clamp(index, 0, Kind.values().length - 1)], Kind::ordinal), SkillEffect::kind,
            ByteBufCodecs.VAR_INT, SkillEffect::player, ByteBufCodecs.VAR_INT, SkillEffect::target, VEC3, SkillEffect::pos,
            ByteBufCodecs.VAR_INT, SkillEffect::value, SkillEffect::new);

    @Override
    public Type<SkillEffect> type() { return TYPE; }

    static void show(ServerPlayer player, Kind kind, int target, Vec3 pos, int value) {
        if (player.connection == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SkillEffect(kind, player.getId(), target, pos, value));
    }

    static void show(ServerPlayer player, Kind kind, int value) { show(player, kind, -1, Vec3.ZERO, value); }
}
