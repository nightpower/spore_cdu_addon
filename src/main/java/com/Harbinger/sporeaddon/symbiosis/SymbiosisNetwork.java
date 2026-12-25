package com.Harbinger.sporeaddon.symbiosis;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SymbiosisNetwork {
    private SymbiosisNetwork() {}

    /** Server to the player it is about. */
    public record Sync(SymbiosisData data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "symbiosis"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(SymbiosisData.CODEC).map(Sync::new, Sync::data);

        @Override
        public Type<Sync> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Sync.TYPE, Sync.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> context.player().setData(AddonAttachments.SYMBIOSIS.get(), payload.data())));
    }
}
