package com.Harbinger.sporeaddon.symbiosis;

import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public class DisinfectorItem extends InjectorItem {
    public DisinfectorItem(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    protected Component refusal(Player player) {
        return Symbiosis.get(player).overload() <= 0
                ? Component.translatable("message.sporeaddon.disinfector.not_needed") : null;
    }

    @Override
    protected void inject(ServerPlayer player) {
        SymbiosisData data = Symbiosis.get(player);
        SymbiosisData after = data.withOverload(data.overload() - AddonConfig.DISINFECTOR_POWER.get().floatValue());
        Symbiosis.set(player, after);
        player.getCooldowns().addCooldown(this, AddonConfig.DISINFECTOR_COOLDOWN.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1, 1.4F);
        player.displayClientMessage(Component.translatable("message.sporeaddon.disinfector.used", Math.round(after.overload())), true);
    }
}
