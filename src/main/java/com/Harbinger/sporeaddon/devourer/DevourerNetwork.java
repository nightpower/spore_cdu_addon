package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.SporeAddon;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class DevourerNetwork {
    private DevourerNetwork() {}

    /**
     * What the HUD shows. Sent once a second and after every meal.
     *
     * @param nextExpiry ticks until the next divine bonus runs out, 0 without one
     * @param active     whether hunger lets the bonus work
     * @param charge     of the burst, 1 is full
     */
    public record Sync(float hunger, float bonus, int nextExpiry, boolean active, float charge) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "devourer"));
        public static final StreamCodec<ByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Sync::hunger,
                ByteBufCodecs.FLOAT, Sync::bonus, ByteBufCodecs.VAR_INT, Sync::nextExpiry, ByteBufCodecs.BOOL, Sync::active, ByteBufCodecs.FLOAT, Sync::charge, Sync::new);

        @Override
        public Type<Sync> type() { return TYPE; }
    }
}
