package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** An empty hunger bar: the player dies and what is left of them walks away with everything they had. */
public final class Starvation {
    public static final ResourceKey<DamageType> DEVOURED =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "devoured"));

    /** Players who are dying of hunger right now, with the mob that is waiting for their items. */
    private static final Map<ServerPlayer, DevouredHost> TURNING = new HashMap<>();

    private Starvation() {}

    /** Null if something kept the player alive. Then nothing appears and the next second tries again. */
    @Nullable
    public static DevouredHost transform(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        DevouredHost host = AddonEntities.DEVOURED_HOST.get().create(level);
        if (host == null || TURNING.containsKey(player)) return null;
        // Before the death, while the equipment is still worn
        host.takeOver(player);
        host.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        TURNING.put(player, host);
        try {
            player.hurt(level.damageSources().source(DEVOURED), Float.MAX_VALUE);
        } finally {
            TURNING.remove(player);
        }
        if (!player.isDeadOrDying()) return null;
        level.addFreshEntity(host);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2, 0.8F);
        player.sendSystemMessage(Component.translatable("message.sporeaddon.devoured",
                player.getBlockX(), player.getBlockY(), player.getBlockZ()).withStyle(ChatFormatting.DARK_RED));
        return host;
    }

    /** With the drops in hand nothing can be doubled, whatever other mods or keepInventory did before. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerDrops(LivingDropsEvent event) {
        DevouredHost host = event.getEntity() instanceof ServerPlayer player ? TURNING.get(player) : null;
        if (host == null) return;
        for (ItemEntity drop : event.getDrops()) host.keep(drop.getItem());
        event.getDrops().clear();
    }

    @SubscribeEvent
    public static void onBossDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob boss) || !boss.getType().is(Devourer.SEED_BOSSES)
                || boss.getRandom().nextDouble() >= DevourerConfig.SEED_CHANCE.get()) return;
        event.getDrops().add(new ItemEntity(boss.level(), boss.getX(), boss.getY(0.5), boss.getZ(), new ItemStack(AddonItems.HUNGER_SEED.get())));
    }
}
