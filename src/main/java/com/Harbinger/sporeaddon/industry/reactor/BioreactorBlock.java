package com.Harbinger.sporeaddon.industry.reactor;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The controller under a fluid tank of Create. The shaft comes out of both sides of the maw. */
public class BioreactorBlock extends HorizontalKineticBlock implements IBE<BioreactorBlockEntity> {
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;

    public BioreactorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(ACTIVE));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis(); }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) { return face.getAxis() == getRotationAxis(state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (BioreactorBlockEntity.massOf(stack) == 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, reactor -> {
                reactor.swallow(stack, 1);
                stack.consume(1, player);
            });
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return onBlockEntityUse(level, pos, reactor -> {
            if (reactor.fuel().isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) player.getInventory().placeItemBackInInventory(reactor.takeFuel(64, false));
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(BioreactorBlockEntity::signal).orElse(0);
    }

    @Override
    public Class<BioreactorBlockEntity> getBlockEntityClass() { return BioreactorBlockEntity.class; }

    @Override
    public BlockEntityType<? extends BioreactorBlockEntity> getBlockEntityType() { return ReactorContent.BIOREACTOR_BE.get(); }
}
