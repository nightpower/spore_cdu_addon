package com.Harbinger.sporeaddon.industry.living;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** Swallows items behind it and hands them on in the direction it faces. A free end grows toward an inventory. */
public class TendonBlock extends BaseEntityBlock implements Growth.Living {
    public static final MapCodec<TendonBlock> CODEC = simpleCodec(TendonBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Swollen by the item inside. */
    public static final BooleanProperty FULL = BooleanProperty.create("full");
    private static final VoxelShape X = Block.box(0, 4, 4, 16, 12, 12), Y = Block.box(4, 0, 4, 12, 16, 12), Z = Block.box(4, 4, 0, 12, 12, 16);

    public TendonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FULL, false).setValue(Growth.SEALED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, FULL, Growth.SEALED); }

    /** Leads away from the block it is placed on. Sneaking turns it around. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, context.isSecondaryUseActive() ? face.getOpposite() : face);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING).getAxis()) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TendonBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, LivingContent.TENDON_BE.get(), TendonBlockEntity::tick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TendonBlockEntity tendon) {
            popResource(level, pos, tendon.takeAll());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Growth.use(stack, state, level, pos, player, hand);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return !state.getValue(Growth.SEALED); }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(Growth.SEALED) || !LivingConfig.GROWTH.get()) return;
        if (random.nextDouble() < LivingConfig.REPAIR_CHANCE.get() && closeGap(state, level, pos)) return;
        if (random.nextDouble() < LivingConfig.TENDON_GROW_CHANCE.get()) reachOut(state, level, pos);
    }

    @Override
    public boolean grow(BlockState state, ServerLevel level, BlockPos pos) { return closeGap(state, level, pos) || reachOut(state, level, pos); }

    /** Joins a tendon that lost the piece before it. */
    private boolean closeGap(BlockState state, ServerLevel level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos next = pos.relative(facing);
        if (!Growth.isFree(level, next)) return false;
        for (int i = -1; i < 6; i++) {
            Direction side = i < 0 ? facing : Direction.from3DDataValue(i);
            BlockPos beyond = next.relative(side);
            BlockState other = level.getBlockState(beyond);
            if (beyond.equals(pos) || !other.is(this) || other.getValue(FACING) == side.getOpposite() || isFed(level, beyond)) continue;
            Growth.place(level, next, defaultBlockState().setValue(FACING, side));
            return true;
        }
        return false;
    }

    private boolean reachOut(BlockState state, ServerLevel level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos next = pos.relative(facing);
        if (!Growth.isFree(level, next)) return false;
        Set<BlockPos> own = sources(level, pos);
        if (own == null) return false;

        BlockPos target = null;
        int reach = LivingConfig.TENDON_REACH.get(), best = Integer.MAX_VALUE;
        for (BlockPos candidate : BlockPos.betweenClosed(next.offset(-reach, -reach, -reach), next.offset(reach, reach, reach))) {
            int distance = candidate.distManhattan(next);
            if (distance >= best || distance > reach || own.contains(candidate) || !level.isLoaded(candidate)) continue;
            BlockEntity entity = level.getBlockEntity(candidate);
            if (entity == null || entity instanceof TendonBlockEntity || !takesItems(level, candidate)) continue;
            best = distance;
            target = candidate.immutable();
        }
        if (target == null) return false;

        Direction way = null;
        for (int i = -1; i < 6; i++) {
            Direction side = i < 0 ? facing : Direction.from3DDataValue(i);
            BlockPos beyond = next.relative(side);
            if (beyond.distManhattan(target) < best && (beyond.equals(target) || Growth.isFree(level, beyond))) {
                way = side;
                break;
            }
        }
        if (way == null) return false;
        Growth.place(level, next, defaultBlockState().setValue(FACING, way));
        return true;
    }

    private static boolean takesItems(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
            if (handler != null && handler.getSlots() > 0) return true;
        }
        return false;
    }

    /** Inventories this row takes from, so that it does not grow back to them. Null if the row is as long as it may be. */
    @Nullable
    private Set<BlockPos> sources(ServerLevel level, BlockPos end) {
        Set<BlockPos> row = new HashSet<>(), sources = new HashSet<>();
        BlockPos pos = end;
        while (pos != null && row.add(pos)) {
            if (row.size() >= LivingConfig.TENDON_MAX_LENGTH.get()) return null;
            sources.add(pos.relative(level.getBlockState(pos).getValue(FACING).getOpposite()));
            pos = feeder(level, pos);
        }
        return sources;
    }

    static boolean isFed(Level level, BlockPos pos) { return feeder(level, pos) != null; }

    /** The tendon that leads into this one. */
    @Nullable
    private static BlockPos feeder(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            BlockState state = level.getBlockState(neighbour);
            if (state.getBlock() instanceof TendonBlock && state.getValue(FACING) == side.getOpposite()) return neighbour;
        }
        return null;
    }
}
