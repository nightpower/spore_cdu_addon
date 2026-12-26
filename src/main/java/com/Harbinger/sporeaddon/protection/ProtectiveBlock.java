package com.Harbinger.sporeaddon.protection;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A building block that keeps the infection away from itself and from what stands on and around it. */
public class ProtectiveBlock extends Block implements Protective {
    private final Tier tier;

    public ProtectiveBlock(Tier tier) {
        super(Protective.properties(tier));
        this.tier = tier;
    }

    @Override
    public Tier tier() { return tier; }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return tier.unbreakable() ? strongDestroyProgress(state, player, level, pos) : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        burn(level, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        describe(lines, true);
    }
}
