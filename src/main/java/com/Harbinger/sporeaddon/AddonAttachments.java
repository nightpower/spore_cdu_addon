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

    /** The mandara on the back of a player. Not saved: it is gone after leaving the world. */
    public static final Supplier<AttachmentType<com.Harbinger.sporeaddon.mutation.skill.Bloom>> BLOOM = ATTACHMENTS.register("bloom",
            () -> AttachmentType.builder(() -> new com.Harbinger.sporeaddon.mutation.skill.Bloom(0, 0, 0, 0, false))
                    .sync(com.Harbinger.sporeaddon.mutation.skill.Bloom.STREAM_CODEC).build());

    /** The hand that feels for ore is out. Not saved, like the mandara. */
    public static final Supplier<AttachmentType<Boolean>> ORE_HAND = ATTACHMENTS.register("ore_hand",
            () -> AttachmentType.builder(() -> false).sync(net.minecraft.network.codec.ByteBufCodecs.BOOL).build());

    /** An infected mob that fights for a player because of the mandara. */
    public static final Supplier<AttachmentType<com.Harbinger.sporeaddon.mutation.skill.Flowered>> FLOWERED = ATTACHMENTS.register("flowered",
            () -> AttachmentType.builder(() -> com.Harbinger.sporeaddon.mutation.skill.Flowered.NONE)
                    .serialize(com.Harbinger.sporeaddon.mutation.skill.Flowered.CODEC)
                    .sync(com.Harbinger.sporeaddon.mutation.skill.Flowered.STREAM_CODEC).build());

    private AddonAttachments() {}
}
