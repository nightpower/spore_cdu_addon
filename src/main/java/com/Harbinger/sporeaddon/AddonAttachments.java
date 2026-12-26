package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class AddonAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SporeAddon.MODID);

    public static final Supplier<AttachmentType<SymbiosisData>> SYMBIOSIS = ATTACHMENTS.register("symbiosis",
            () -> AttachmentType.builder(() -> SymbiosisData.NONE).serialize(SymbiosisData.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<com.Harbinger.sporeaddon.mutation.MutationState>> MUTATIONS = ATTACHMENTS.register("mutations",
            () -> AttachmentType.builder(() -> com.Harbinger.sporeaddon.mutation.MutationState.NONE)
                    .serialize(com.Harbinger.sporeaddon.mutation.MutationState.CODEC).copyOnDeath().build());

    /** Without copyOnDeath: death ends hunger and every collected bonus. */
    public static final Supplier<AttachmentType<com.Harbinger.sporeaddon.devourer.DevourerState>> DEVOURER = ATTACHMENTS.register("devourer",
            () -> AttachmentType.builder(() -> com.Harbinger.sporeaddon.devourer.DevourerState.NONE)
                    .serialize(com.Harbinger.sporeaddon.devourer.DevourerState.CODEC).build());

    /** Percent of flesh on a Create machine. */
    public static final Supplier<AttachmentType<Integer>> OVERGROWTH = ATTACHMENTS.register("overgrowth",
            () -> AttachmentType.builder(() -> 0).serialize(com.mojang.serialization.Codec.intRange(0, 100))
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    private AddonAttachments() {}
}
