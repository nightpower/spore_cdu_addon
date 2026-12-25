package com.Harbinger.sporeaddon;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class AddonBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, SporeAddon.MODID);

    public static final Supplier<Block> MODULAR_CDU = BLOCKS.register("modular_cdu",
            () -> new ModularCDUBlock(BlockBehaviour.Properties.of().strength(3.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion().lightLevel(state -> state.hasProperty(ModularCDUBlock.LIT) && state.getValue(ModularCDUBlock.LIT) ? 15 : 0)));

    public static final Supplier<Block> SPORE_RADAR = BLOCKS.register("spore_radar",
            () -> new SporeRadarBlock(BlockBehaviour.Properties.of().strength(3.0F, 6.0F).requiresCorrectToolForDrops().noOcclusion()));

    public static final Supplier<Block> DNA_EXTRACTOR = BLOCKS.register("dna_extractor",
            () -> new com.Harbinger.sporeaddon.dna.DnaExtractorBlock(BlockBehaviour.Properties.of().strength(3.0F, 6.0F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(com.Harbinger.sporeaddon.dna.DnaExtractorBlock.LIT) ? 7 : 0)));

    public static final Supplier<Block> FUNGAL_SPROUT = BLOCKS.register("fungal_sprout",
            () -> new com.Harbinger.sporeaddon.dna.FungalSproutBlock(BlockBehaviour.Properties.of().instabreak().noCollission().noOcclusion()
                    .sound(net.minecraft.world.level.block.SoundType.FUNGUS).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
}
