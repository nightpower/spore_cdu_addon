package com.Harbinger.sporeaddon.industry.defence;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Blows clean air out of its front while a shaft at its back turns it. */
public class SporeFilterBlock extends DirectionalKineticBlock implements IBE<SporeFilterBlockEntity> {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public SporeFilterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(LIT));
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(FACING).getAxis(); }

    @Override
    public Class<SporeFilterBlockEntity> getBlockEntityClass() { return SporeFilterBlockEntity.class; }

    @Override
    public BlockEntityType<? extends SporeFilterBlockEntity> getBlockEntityType() { return DefenceContent.SPORE_FILTER_BE.get(); }
}
