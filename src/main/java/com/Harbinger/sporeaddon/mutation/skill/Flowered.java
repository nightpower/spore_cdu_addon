package com.Harbinger.sporeaddon.mutation.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * An infected mob with a flower on its back.
 *
 * @param owner  the player it fights for
 * @param since  game time at which the flower took it over
 * @param until  game time at which it falls apart
 * @param spread the flower came from another mob that died. It does not spread a second time
 */
public record Flowered(UUID owner, long since, long until, boolean spread) {
    public static final Flowered NONE = new Flowered(new UUID(0, 0), 0, 0, true);

    public static final Codec<Flowered> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Flowered::owner), Codec.LONG.fieldOf("since").forGetter(Flowered::since),
            Codec.LONG.fieldOf("until").forGetter(Flowered::until), Codec.BOOL.fieldOf("spread").forGetter(Flowered::spread)
    ).apply(instance, Flowered::new));

    public static final StreamCodec<ByteBuf, Flowered> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Flowered::owner, ByteBufCodecs.VAR_LONG, Flowered::since, ByteBufCodecs.VAR_LONG, Flowered::until,
            ByteBufCodecs.BOOL, Flowered::spread, Flowered::new);
}
