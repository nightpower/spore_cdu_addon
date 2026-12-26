package com.Harbinger.sporeaddon.industry.living;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.AbstractShaftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A shaft of vertebrae. Its free ends grow on along the axis, which also heals a gap in the middle. */
public class SpineShaftBlock extends AbstractShaftBlock implements Growth.Living {
    private static final VoxelShape X = Block.box(0, 5, 5, 16, 11, 11), Y = Block.box(5, 0, 5, 11, 16, 11), Z = Block.box(5, 5, 0, 11, 11, 16);

    public SpineShaftBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Growth.SEALED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(Growth.SEALED));
    }

    @Override
    public BlockEntityType<? extends KineticBlockEntity> getBlockEntityType() { return LivingContent.SPINE_SHAFT_BE.get(); }

    /** The block entity renderer draws it, turning. */
    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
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
        if (random.nextDouble() < LivingConfig.REPAIR_CHANCE.get() && grow(state, level, pos, true)) return;
        if (random.nextDouble() < LivingConfig.SPINE_GROW_CHANCE.get()) grow(state, level, pos, false);
    }

    @Override
    public boolean grow(BlockState state, ServerLevel level, BlockPos pos) {
        return grow(state, level, pos, true) || grow(state, level, pos, false);
    }

    private boolean grow(BlockState state, ServerLevel level, BlockPos pos, boolean onlyGaps) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean first = level.random.nextBoolean();
        for (int i = 0; i < 2; i++) {
            Direction side = Direction.get(first == (i == 0) ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE, axis);
            BlockPos next = pos.relative(side);
            if (!Growth.isFree(level, next) || wouldBreak(level, pos, next.relative(side), side)) continue;
            BlockState beyond = level.getBlockState(next.relative(side));
            boolean gap = beyond.is(this) && beyond.getValue(AXIS) == axis;
            if (onlyGaps ? !gap : length(level, pos, axis) >= LivingConfig.SPINE_MAX_LENGTH.get()) continue;
            Growth.place(level, next, defaultBlockState().setValue(AXIS, axis));
            return true;
        }
        return false;
    }

    /** Create breaks a shaft that joins two shafts turning against each other, and it would grow and break for ever. */
    private static boolean wouldBreak(ServerLevel level, BlockPos pos, BlockPos beyond, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof KineticBlockEntity mine) || !(level.getBlockEntity(beyond) instanceof KineticBlockEntity other)) return false;
        BlockState state = other.getBlockState();
        return state.getBlock() instanceof com.simibubi.create.content.kinetics.base.IRotate rotate
                && rotate.hasShaftTowards(level, beyond, state, side.getOpposite())
                && mine.getTheoreticalSpeed() * other.getTheoreticalSpeed() < 0;
    }

    private int length(ServerLevel level, BlockPos pos, Direction.Axis axis) {
        int length = 1, limit = LivingConfig.SPINE_MAX_LENGTH.get();
        for (Direction.AxisDirection way : Direction.AxisDirection.values()) {
            BlockPos.MutableBlockPos cursor = pos.mutable();
            Direction side = Direction.get(way, axis);
            while (length < limit) {
                BlockState state = level.getBlockState(cursor.move(side));
                if (!state.is(this) || state.getValue(AXIS) != axis) break;
                length++;
            }
        }
        return length;
    }
}
