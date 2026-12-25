package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Dropped by bosses. Used in the hand it drinks absorption DNA of the player and becomes the strain. */
public class HungerSeedItem extends Item {
    public HungerSeedItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.consume(stack);
        SymbiosisData data = Symbiosis.get(player);
        int cost = DevourerConfig.STRAIN_COST.get();
        if (!data.symbiote() || data.dna(DnaBranch.ABSORPTION) < cost) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.hunger_seed.need", cost).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        Symbiosis.set(player, data.withDna(DnaBranch.ABSORPTION, data.dna(DnaBranch.ABSORPTION) - cost));
        level.playSound(null, player.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.5F, 0.6F);
        ItemStack strain = new ItemStack(AddonItems.DEVOURER_STRAIN.get());
        stack.shrink(1);
        if (stack.isEmpty()) return InteractionResultHolder.consume(strain);
        if (!player.getInventory().add(strain)) player.drop(strain, false);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.sporeaddon.hunger_seed").withStyle(ChatFormatting.DARK_RED));
        lines.add(Component.translatable("tooltip.sporeaddon.hunger_seed.use").withStyle(ChatFormatting.GRAY));
    }
}
