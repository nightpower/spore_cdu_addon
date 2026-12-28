package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.ExtremelySusThings.CustomJsonReader.SporeConversionData;
import com.Harbinger.Spore.core.SConfig;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.SporeAddon;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A grown worm in the Nether infects it from the ground under itself outwards, along every floor, wall and ceiling.
 * It ends with the worm. The next one goes on through what is infected already.
 */
public final class NetherBlight {
    /** What has no infected form of its own in Spore. */
    private static final TagKey<Block> NETHER_GROUND = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "nether_blight"));
    private static final TagKey<Block> GROUND_FOLIAGE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("spore", "ground_foliage"));
    private static final TagKey<Block> ROOF_FOLIAGE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("spore", "roof_foliage"));
    /** Blocks looked at for each one that may be infected, so that old infection is crossed quickly. */
    private static final int LOOKS = 8;
    private static final int REST = 200;
    private static final float FOLIAGE = 0.05F;
    /** No neighbour updates: nothing around a block cares that it is infected now. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** All worms of a level share its limit. */
    private static final class Budget {
        long time;
        int left;
    }

    private static final Map<ServerLevel, Budget> BUDGETS = new WeakHashMap<>();

    private static List<? extends String> pairsFrom;
    private static Map<Block, Block> pairs = Map.of();

    private final FleshWorm worm;
    private final LongArrayFIFOQueue front = new LongArrayFIFOQueue();
    private final LongOpenHashSet seen = new LongOpenHashSet();
    private int rest;

    public NetherBlight(FleshWorm worm) { this.worm = worm; }

    void tick(ServerLevel level) {
        if (level.dimension() == Level.NETHER && worm.stage() >= UnknownConfig.NETHER_BLIGHT_STAGE.get() && EventHooks.canEntityGrief(level, worm)) spread(level);
    }

    /** One tick of it, whatever the dimension. */
    public void spread(ServerLevel level) {
        if (rest > 0) {
            rest--;
            return;
        }
        if (front.isEmpty()) {
            seen.clear();
            BlockPos start = start(level);
            if (start == null) {
                rest = 20;
                return;
            }
            add(start.asLong());
        }
        Budget budget = BUDGETS.computeIfAbsent(level, key -> new Budget());
        if (budget.time != level.getGameTime()) {
            budget.time = level.getGameTime();
            budget.left = UnknownConfig.NETHER_BLIGHT_SPEED.get();
        }
        double radius = Math.pow(UnknownConfig.NETHER_BLIGHT_RADIUS.get(), 2);
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        for (int looks = budget.left * LOOKS; looks > 0 && budget.left > 0 && !front.isEmpty(); looks--) {
            long key = front.dequeueLong();
            // A ragged edge instead of a perfect circle
            if (worm.getRandom().nextInt(4) == 0) {
                front.enqueue(key);
                continue;
            }
            BlockPos pos = BlockPos.of(key);
            if (infect(level, pos)) budget.left--;
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                next.setWithOffset(pos, x, y, z);
                if (next.distToCenterSqr(worm.position()) > radius || seen.contains(next.asLong()) || !level.isLoaded(next)) continue;
                if (isSurface(level, next)) add(next.asLong());
            }
        }
        if (front.isEmpty()) rest = REST;
    }

    /** For tests, which do not wait for the next tick. */
    public static void resetLimit(ServerLevel level) { BUDGETS.remove(level); }

    private void add(long pos) {
        if (seen.add(pos)) front.enqueue(pos);
    }

    @Nullable
    private BlockPos start(ServerLevel level) {
        for (BlockPos pos : BlockPos.withinManhattan(worm.blockPosition(), 3, 8, 3)) {
            if (level.isLoaded(pos) && isSurface(level, pos)) return pos.immutable();
        }
        return null;
    }

    private static boolean isSurface(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).isSolidRender(level, pos)) return false;
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (level.isLoaded(beside) && !level.getBlockState(beside).isSolidRender(level, beside)) return true;
        }
        return false;
    }

    /** Places under a protective block refuse the change on their own. */
    private boolean infect(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos), infected = infected(state);
        if (infected == null || state.hasBlockEntity() || !level.setBlock(pos, infected, FLAGS)) return false;
        if (worm.getRandom().nextFloat() < FOLIAGE) grow(level, pos);
        return true;
    }

    /** Spore's own list of blocks and their infected forms, read again when its config has changed. */
    private static Map<Block, Block> pairs() {
        List<? extends String> list = SConfig.DATAGEN.block_infection.get();
        if (list != pairsFrom) {
            Map<Block, Block> read = new IdentityHashMap<>();
            for (String line : list) {
                String[] pair = line.split("\\|");
                if (pair.length != 2) continue;
                Block from = block(pair[0]), to = block(pair[1]);
                if (from != Blocks.AIR && to != Blocks.AIR) read.put(from, to);
            }
            pairs = read;
            pairsFrom = list;
        }
        return pairs;
    }

    private static Block block(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id.trim());
        return key == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(key);
    }

    @Nullable
    private static BlockState infected(BlockState state) {
        Block own = SporeConversionData.getResult(state.getBlock());
        if (own == null) own = pairs().get(state.getBlock());
        if (own != null) return own.defaultBlockState();
        if (state.is(BlockTags.CRIMSON_STEMS) || state.is(BlockTags.WARPED_STEMS)) {
            BlockState log = Sblocks.ROTTEN_LOG.get().defaultBlockState();
            return state.hasProperty(RotatedPillarBlock.AXIS) && log.hasProperty(RotatedPillarBlock.AXIS)
                    ? log.setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS)) : log;
        }
        return state.is(NETHER_GROUND) ? Sblocks.INFESTED_NETHERRACK.get().defaultBlockState() : null;
    }

    private void grow(ServerLevel level, BlockPos pos) {
        boolean floor = level.isEmptyBlock(pos.above());
        if (!floor && !level.isEmptyBlock(pos.below())) return;
        BlockPos spot = floor ? pos.above() : pos.below();
        BuiltInRegistries.BLOCK.getRandomElementOf(floor ? GROUND_FOLIAGE : ROOF_FOLIAGE, worm.getRandom()).ifPresent(plant -> {
            BlockState state = plant.value().defaultBlockState();
            if (!floor && state.getBlock().getStateDefinition().getProperty("hanging") instanceof net.minecraft.world.level.block.state.properties.BooleanProperty hanging) {
                state = state.setValue(hanging, true);
            }
            if (state.canSurvive(level, spot)) level.setBlock(spot, state, Block.UPDATE_CLIENTS);
        });
    }
}
