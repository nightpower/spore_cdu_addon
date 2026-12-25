package com.Harbinger.sporeaddon.symbiosis;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Held down for a moment and then injected into the player who holds it. */
public abstract class InjectorItem extends Item {
    private static final int USE_TICKS = 32;

    protected InjectorItem(Properties properties) {
        super(properties);
    }

    /** Why the player cannot use it right now, or null if they can. */
    @Nullable
    protected abstract Component refusal(Player player);

    protected abstract void inject(ServerPlayer player);

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        Component refusal = refusal(player);
        if (refusal != null) {
            if (!level.isClientSide) player.displayClientMessage(refusal, true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player && refusal(player) == null) {
            inject(player);
            stack.consume(1, player);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return USE_TICKS; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip." + getDescriptionId().substring("item.".length()) + ".desc")
                .withStyle(ChatFormatting.GRAY));
    }
}
