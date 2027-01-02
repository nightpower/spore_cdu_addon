package com.Harbinger.sporeaddon.mutation.skill;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * The mandara on the back of a player, in game time. Everyone who sees the player knows it, so the flower needs no packets of its own.
 *
 * @param since when the bud came out
 * @param full  when it is fully open
 * @param until when it closes, or when it was let go
 * @param open  the spores are out
 */
public record Bloom(long since, long full, long until, int level, boolean open) {
    /** How long it takes to fold away. */
    public static final int CLOSING = 16;

    public static final StreamCodec<ByteBuf, Bloom> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Bloom::since, ByteBufCodecs.VAR_LONG, Bloom::full, ByteBufCodecs.VAR_LONG, Bloom::until,
            ByteBufCodecs.VAR_INT, Bloom::level, ByteBufCodecs.BOOL, Bloom::open, Bloom::new);

    Bloom opened() { return new Bloom(since, full, until, level, true); }

    Bloom endingAt(long now) { return new Bloom(since, full, now, level, open); }

    public boolean isOver(double now) { return now >= until; }

    public boolean isGone(double now) { return now >= until + CLOSING; }

    /** 0 is a closed bud, 1 the open flower. */
    public float openness(double now) {
        float reached = (float) Mth.clamp((Math.min(now, until) - since) / Math.max(1, full - since), 0, 1);
        return reached * (1 - wilt(now));
    }

    /** How much of it is there at all: it grows out of the back first and sinks into it in the end. */
    public float size(double now) { return (float) Mth.clamp((now - since) / 8, 0, 1) * (1 - wilt(now) * wilt(now)); }

    private float wilt(double now) { return (float) Mth.clamp((now - until) / CLOSING, 0, 1); }
}
