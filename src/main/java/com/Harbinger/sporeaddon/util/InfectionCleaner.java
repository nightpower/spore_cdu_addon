package com.Harbinger.sporeaddon.util;

import com.Harbinger.Spore.ExtremelySusThings.CustomJsonReader.SporeCduConversionData;
import com.Harbinger.Spore.ExtremelySusThings.Utilities;
import com.Harbinger.Spore.core.SConfig;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.industry.MachineInfection;
import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The one place that knows how an infected block turns back into a clean one. */
public final class InfectionCleaner {
    public static final TagKey<Block> REMOVABLE_FOLIAGE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("spore", "removable_foliage"));

    private static List<? extends String> parsedFrom;
    private static Map<Block, Block> configConversions = Map.of();

    private InfectionCleaner() {}

    /** Slow, partial cleaning used by the CDU: every block only has a chance to be cleaned per cycle. */
    public static void cleanGradually(Level level, BlockPos pos, RandomSource random) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || MachineInfection.clean(level, pos, 10)) return;

        if (state.is(REMOVABLE_FOLIAGE) && random.nextFloat() < 0.2F) {
            level.removeBlock(pos, false);
            return;
        }
        if (state.is(Sblocks.REMAINS.get())) {
            level.setBlock(pos, Sblocks.FROZEN_REMAINS.get().defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (random.nextFloat() < 0.2F) {
            BlockState converted = convert(state);
            if (converted != null) {
                level.setBlock(pos, converted, Block.UPDATE_ALL);
                return;
            }
        }
        if (random.nextFloat() < 0.1F) {
            BlockState frozen = freeze(state);
            if (frozen != null) level.setBlock(pos, frozen, Block.UPDATE_ALL);
        }
    }

    /**
     * Cleans the block right away.
     *
     * @param force also handle Spore blocks that no conversion list mentions
     */
    public static void cleanFully(Level level, BlockPos pos, boolean force) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || MachineInfection.clean(level, pos, MachineInfection.JAMMED)) return;

        // By tag, so that growths of this addon go as well
        BlockState result = state.is(REMOVABLE_FOLIAGE) ? Blocks.AIR.defaultBlockState() : convert(state);
        if (result == null) result = freeze(state);
        if (result == null && force) result = guessCleanState(state);
        if (result == null || result == state) return;

        if (result.isAir()) {
            level.removeBlock(pos, false);
        } else {
            level.setBlock(pos, result, Block.UPDATE_ALL);
        }
    }

    /**
     * What the antigen does: like {@link #cleanFully}, but flesh and bile are gone instead of frozen, and nothing of Spore is spared.
     *
     * @return whether the block changed
     */
    public static boolean eradicate(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) return false;
        if (MachineInfection.clean(level, pos, MachineInfection.JAMMED)) return true;
        if (!Protection.isInfection(state) && !state.is(REMOVABLE_FOLIAGE)) return false;
        if (convert(state) == null && freeze(state) != null) return level.removeBlock(pos, false);
        cleanFully(level, pos, true);
        return level.getBlockState(pos) != state;
    }

    @Nullable
    private static BlockState convert(BlockState state) {
        Block target = SporeCduConversionData.getResult(state.getBlock());
        if (target == null) target = configConversions().get(state.getBlock());
        return target == null ? null : copyProperties(state, target.defaultBlockState());
    }

    @Nullable
    private static BlockState freeze(BlockState state) {
        if (state.is(Sblocks.REMAINS.get())) return Sblocks.FROZEN_REMAINS.get().defaultBlockState();
        if (state.is(Utilities.biomass) || state.is(Sblocks.MEMBRANE_BLOCK.get())) {
            return Sblocks.FROST_BURNED_BIOMASS.get().defaultBlockState();
        }
        if (state == Sblocks.BILE.get().defaultBlockState()) return Sblocks.CRUSTED_BILE.get().defaultBlockState();
        return null;
    }

    @Nullable
    private static BlockState guessCleanState(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("spore")) return null;

        if (state.is(REMOVABLE_FOLIAGE) || state.is(BlockTags.LEAVES) || state.is(BlockTags.SMALL_FLOWERS)
                || state.is(BlockTags.TALL_FLOWERS) || state.is(BlockTags.REPLACEABLE)) {
            return Blocks.AIR.defaultBlockState();
        }
        String path = id.getPath();
        if (path.contains("deepslate")) return Blocks.DEEPSLATE.defaultBlockState();
        if (path.contains("stone")) return Blocks.STONE.defaultBlockState();
        if (path.contains("sand")) return Blocks.SAND.defaultBlockState();
        if (path.contains("dirt") || path.contains("soil")) return Blocks.DIRT.defaultBlockState();
        if (path.contains("gravel")) return Blocks.GRAVEL.defaultBlockState();
        if (path.contains("grass")) return Blocks.GRASS_BLOCK.defaultBlockState();
        return state.isSolid() ? null : Blocks.AIR.defaultBlockState();
    }

    /** Spore's own "from|to" config list, parsed once and again only after the config changes. */
    private static Map<Block, Block> configConversions() {
        List<? extends String> source = SConfig.DATAGEN.block_cleaning.get();
        if (source != parsedFrom) {
            Map<Block, Block> parsed = new HashMap<>();
            for (String entry : source) {
                String[] parts = entry.split("\\|");
                if (parts.length < 2) continue;
                ResourceLocation from = ResourceLocation.tryParse(parts[0]);
                ResourceLocation to = ResourceLocation.tryParse(parts[1]);
                if (from == null || to == null) continue;
                Block fromBlock = BuiltInRegistries.BLOCK.get(from);
                Block toBlock = BuiltInRegistries.BLOCK.get(to);
                if (fromBlock != Blocks.AIR && toBlock != Blocks.AIR) parsed.put(fromBlock, toBlock);
            }
            configConversions = parsed;
            parsedFrom = source;
        }
        return configConversions;
    }

    private static BlockState copyProperties(BlockState from, BlockState to) {
        for (Property<?> property : from.getProperties()) {
            to = copyProperty(from, to, property);
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState from, BlockState to, Property<T> property) {
        return to.hasProperty(property) ? to.setValue(property, from.getValue(property)) : to;
    }
}
