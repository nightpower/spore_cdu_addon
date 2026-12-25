package com.Harbinger.sporeaddon.symbiosis;

import com.Harbinger.sporeaddon.AddonAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** Entry point for reading and changing a player's symbiosis. */
public final class Symbiosis {
    private Symbiosis() {}

    public static SymbiosisData get(Player player) {
        return player.getData(AddonAttachments.SYMBIOSIS.get());
    }

    public static boolean isSymbiote(Player player) {
        return get(player).symbiote();
    }

    public static void set(ServerPlayer player, SymbiosisData data) {
        player.setData(AddonAttachments.SYMBIOSIS.get(), data);
        sync(player);
    }

    /** Contact time changes every second and the client has no use for it, so it is stored without a packet. */
    static void setContactTicks(ServerPlayer player, int ticks) {
        player.setData(AddonAttachments.SYMBIOSIS.get(), get(player).withContactTicks(ticks));
    }

    public static void sync(ServerPlayer player) {
        // Test players have no real connection
        if (player.connection != null) PacketDistributor.sendToPlayer(player, new SymbiosisNetwork.Sync(get(player)));
    }

    public static void infect(ServerPlayer player) {
        if (isSymbiote(player)) return;
        set(player, get(player).withSymbiote(true));
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_INFECT, SoundSource.PLAYERS, 1, 0.7F);
        player.sendSystemMessage(Component.translatable("message.sporeaddon.symbiosis.start").withStyle(net.minecraft.ChatFormatting.DARK_RED));
    }

    public static void addOverload(ServerPlayer player, double percent) {
        SymbiosisData data = get(player);
        if (!data.symbiote() || percent <= 0 || data.overload() >= SymbiosisData.MAX_OVERLOAD) return;
        set(player, data.withOverload(data.overload() + (float) percent));
    }
}
