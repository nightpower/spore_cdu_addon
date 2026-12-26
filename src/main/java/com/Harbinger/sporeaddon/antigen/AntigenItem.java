package com.Harbinger.sporeaddon.antigen;

import com.Harbinger.sporeaddon.industry.defence.SprayerBlockEntity;
import com.Harbinger.sporeaddon.util.InfectionCleaner;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

/** Works a number of times: on the ground, in a sprayer, in a brewing stand, in a mixer and in crafting. */
public class AntigenItem extends Item {
    private static final int SOLUTION_PER_USE = 1000, COOLDOWN = 40;

    public AntigenItem(Properties properties) { super(properties); }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) { return stack.getDamageValue() + 1 < stack.getMaxDamage(); }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
        ItemStack rest = stack.copyWithCount(1);
        rest.setDamageValue(stack.getDamageValue() + 1);
        return rest;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(AntigenContent.CULTURE.get()); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos) instanceof SprayerBlockEntity sprayer) {
            IFluidHandler tank = sprayer.getFluidHandler(null);
            FluidStack portion = new FluidStack(AntigenContent.SOLUTION.get(), SOLUTION_PER_USE);
            if (tank.fill(portion, IFluidHandler.FluidAction.SIMULATE) < SOLUTION_PER_USE) return fail(player, "message.sporeaddon.antigen.full");
            tank.fill(portion, IFluidHandler.FluidAction.EXECUTE);
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1, 0.8F);
        } else {
            if (cleanAround(level, Vec3.atCenterOf(pos), AntigenConfig.RADIUS.get()) == 0) return fail(player, "message.sporeaddon.antigen.clean");
            if (player != null) player.getCooldowns().addCooldown(this, COOLDOWN);
        }
        if (player != null) context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        return InteractionResult.CONSUME;
    }

    private static InteractionResult fail(Player player, String message) {
        if (player != null) player.displayClientMessage(Component.translatable(message), true);
        return InteractionResult.FAIL;
    }

    /** @return how many blocks were cleaned */
    static int cleanAround(ServerLevel level, Vec3 center, int radius) {
        int cleaned = 0;
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.withinManhattan(middle, radius, radius, radius)) {
            if (pos.distSqr(middle) > radius * radius + 1 || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (InfectionCleaner.eradicate(level, pos.immutable(), state)) cleaned++;
        }
        if (cleaned > 0) {
            double wide = radius / 2.0;
            level.sendParticles(ParticleTypes.WAX_ON, center.x, center.y + 0.5, center.z, 40 * radius, wide, wide / 2, wide, 0);
            level.playSound(null, middle, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.6F);
        }
        return cleaned;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.sporeaddon.antigen.uses", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage())
                .withStyle(ChatFormatting.GOLD));
        for (int i = 1; i <= 3; i++) lines.add(Component.translatable("tooltip.sporeaddon.antigen." + i).withStyle(ChatFormatting.GRAY));
    }
}
