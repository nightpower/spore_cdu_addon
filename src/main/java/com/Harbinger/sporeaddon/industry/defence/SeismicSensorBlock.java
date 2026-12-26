package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.sporeaddon.unknown.FleshWorm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Gives a redstone signal while a worm digs nearby, the closer the stronger. */
public class SeismicSensorBlock extends Block {
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    private static final int INTERVAL = 10;

    public SeismicSensorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(POWER); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, INTERVAL);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, INTERVAL);
        int power = feel(level, ShipSpace.toWorld(level, Vec3.atCenterOf(pos)));
        if (power == state.getValue(POWER)) return;
        level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_ALL);
        if (state.getValue(POWER) == 0) level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
    }

    /** From 1 at the edge of the range to 15 right here, 0 if nothing digs. */
    static int feel(ServerLevel level, Vec3 center) {
        double range = DefenceConfig.SENSOR_RANGE.get(), nearest = Double.MAX_VALUE;
        for (FleshWorm worm : level.getEntitiesOfClass(FleshWorm.class, AABB.ofSize(center, range * 2, range * 2, range * 2),
                worm -> worm.isAlive() && worm.isBurrowing())) {
            nearest = Math.min(nearest, worm.position().distanceTo(center));
        }
        return nearest > range ? 0 : Mth.clamp(Mth.ceil(15 * (1 - nearest / range)), 1, 15);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return state.getValue(POWER); }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) { return state.getValue(POWER); }
}
