package com.Harbinger.sporeaddon.protection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** A protective door that a player opens by hand and mobs do not open at all. */
public class ProtectiveDoor extends DoorBlock implements Protective {
    private final Tier tier;

    public ProtectiveDoor(Tier tier) {
        super(BlockSetType.IRON, Protective.properties(tier).noOcclusion());
        this.tier = tier;
    }

    @Override
    public Tier tier() { return tier; }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return tier.unbreakable() ? strongDestroyProgress(state, player, level, pos) : super.getDestroyProgress(state, player, level, pos);
    }

    /** The iron type keeps out the infected and zombies, who only open and break doors that open by hand. Players still can. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        setOpen(player, level, state, pos, !isOpen(state));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** An unbreakable door also stays when the block under it is gone. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (tier.unbreakable() && side == Direction.DOWN && state.getValue(HALF) == DoubleBlockHalf.LOWER) return state;
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        describe(lines, false);
    }
}
