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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Stairs of a protective block. */
public class ProtectiveStairs extends StairBlock implements Protective {
    private final Tier tier;

    public ProtectiveStairs(Tier tier, BlockState full) {
        super(full, Protective.properties(tier));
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
