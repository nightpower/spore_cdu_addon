package com.Harbinger.sporeaddon.symbiosis;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public class SporeSyringeItem extends InjectorItem {
    public SporeSyringeItem(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    protected Component refusal(Player player) {
        return Symbiosis.isSymbiote(player) ? Component.translatable("message.sporeaddon.symbiosis.already") : null;
    }

    @Override
    protected void inject(ServerPlayer player) {
        Symbiosis.infect(player);
    }
}
