package com.Harbinger.sporeaddon.industry.living;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.ItemAbilities;

/** What spine shafts and tendons have in common: where they may grow, and how a player stops or feeds them. */
final class Growth {
    /** Cut or waxed, it does not grow any more. */
    static final BooleanProperty SEALED = BooleanProperty.create("sealed");

    interface Living {
        /** Tries to grow or to close a gap once. */
        boolean grow(BlockState state, ServerLevel level, BlockPos pos);
    }

    private Growth() {}

    /** Only air and plants that a placed block would replace too, never a liquid. */
    static boolean isFree(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && (state.is(BlockTags.REPLACEABLE_BY_TREES) || state.is(BlockTags.REPLACEABLE)) && !state.is(BlockTags.FIRE);
    }

    static void place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.4F, 0.7F);
    }

    /** Shears and honeycomb stop the growth, bone meal wakes it and lets it grow at once. */
    static ItemInteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        boolean cut = stack.canPerformAction(ItemAbilities.SHEARS_CARVE);
        if (cut || stack.is(Items.HONEYCOMB)) {
            if (state.getValue(SEALED)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level instanceof ServerLevel server) {
                server.setBlock(pos, state.setValue(SEALED, true), Block.UPDATE_ALL);
                if (cut) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                else stack.consume(1, player);
                tell(server, pos, player, "sealed", cut ? SoundEvents.SHEEP_SHEAR : SoundEvents.HONEYCOMB_WAX_ON, ParticleTypes.WAX_ON);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.BONE_MEAL)) {
            if (level instanceof ServerLevel server) {
                boolean woken = state.getValue(SEALED);
                BlockState awake = state.setValue(SEALED, false);
                if (woken) server.setBlock(pos, awake, Block.UPDATE_ALL);
                boolean grown = LivingConfig.GROWTH.get() && ((Living) state.getBlock()).grow(awake, server, pos);
                if (!woken && !grown) return ItemInteractionResult.CONSUME;
                stack.consume(1, player);
                tell(server, pos, player, grown ? "grown" : "awake", SoundEvents.BONE_MEAL_USE, ParticleTypes.HAPPY_VILLAGER);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static void tell(ServerLevel level, BlockPos pos, Player player, String message, SoundEvent sound, ParticleOptions particle) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
        level.sendParticles(particle, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0);
        player.displayClientMessage(Component.translatable("message.sporeaddon.living." + message), true);
    }
}
