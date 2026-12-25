package com.Harbinger.sporeaddon.control;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

import javax.annotation.Nullable;
import java.util.UUID;

/** What happens when a symbiote loses control, and which of the two endings follows. */
public final class LossOfControl {
    private static final double ANNOUNCE_DISTANCE = 128;
    /** After a restart kept chunks need a moment before a doppelganger can be called lost. */
    private static final int LOST_AFTER_TICKS = 1200;

    private LossOfControl() {}

    /** Everything this package needs besides its registry entries. */
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ChunkHold::register);
        NeoForge.EVENT_BUS.register(ControlEvents.class);
        NeoForge.EVENT_BUS.addListener(ControlCommand::register);
    }

    private static int totalLevels(SymbiosisData data) {
        return data.mutations().values().stream().mapToInt(Integer::intValue).sum();
    }

    /** 0 without mutations, 1 at the maximum. */
    public static float development(SymbiosisData data) {
        return Mth.clamp((float) totalLevels(data) / AddonConfig.FULLY_EVOLVED_LEVELS.get(), 0, 1);
    }

    /** The only place that decides what "maximum mutation" means. */
    public static boolean isFullyEvolved(SymbiosisData data) {
        return data.symbiote() && totalLevels(data) >= AddonConfig.FULLY_EVOLVED_LEVELS.get();
    }

    public static boolean isMutant(@Nullable Entity entity) {
        return entity != null && (SporeMobs.isSpore(entity) || entity instanceof AlphaDoppelganger || entity instanceof SuperNestHeart);
    }

    /** Scenario B: a fully mutated player killed by mutants, normally only in hardcore. */
    public static boolean leadsToGlobalEvolution(SymbiosisData data, @Nullable Entity killer, boolean hardcore) {
        return AddonConfig.GLOBAL_EVOLUTION_ENABLED.get() && (hardcore || !AddonConfig.GLOBAL_EVOLUTION_HARDCORE_ONLY.get())
                && isFullyEvolved(data) && isMutant(killer);
    }

    /** Called once a second for players with full overload. */
    public static void check(ServerPlayer player) {
        if (Symbiosis.get(player).overload() < SymbiosisData.MAX_OVERLOAD || !Symbiosis.isSymbiote(player)) return;
        MinecraftServer server = player.server;
        ControlData data = ControlData.get(server);
        UUID hunter = data.hunterOf(player.getUUID());
        if (hunter != null) {
            // One at a time: the next one waits until this one is dealt with
            if (findDoppelganger(server, player.getUUID()) != null || server.getTickCount() < LOST_AFTER_TICKS) return;
            data.removeHunt(hunter);
        }
        giveBirth(player);
    }

    /** Tears the doppelganger out of the player. Does nothing and returns null if it cannot appear. */
    @Nullable
    public static AlphaDoppelganger giveBirth(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!AddonConfig.DOPPELGANGER_ENABLED.get() || level.getDifficulty() == Difficulty.PEACEFUL) return null;
        AlphaDoppelganger doppelganger = AddonEntities.ALPHA_DOPPELGANGER.get().create(level);
        if (doppelganger == null) return null;

        SymbiosisData data = Symbiosis.get(player);
        doppelganger.copyFrom(player, 0);
        doppelganger.setPower(development(data));
        doppelganger.setCustomName(Component.translatable("entity.sporeaddon.alpha_doppelganger.of", player.getGameProfile().getName()));
        Vec3 spot = SpawnSpots.near(level, doppelganger.getType(), player.position(), 2, 4, 2);
        if (spot == null) spot = player.position();
        doppelganger.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180, 0);
        if (!level.addFreshEntity(doppelganger)) return null;
        ControlData.get(level.getServer()).addHunt(player.getUUID(), doppelganger.getUUID());
        doppelganger.holdChunk();

        Symbiosis.set(player, data.withOverload(0));
        // The birth hurts but never kills
        float loss = (float) (player.getMaxHealth() * AddonConfig.BIRTH_HEALTH_LOSS.get());
        player.setHealth(Math.max(Math.min(1, player.getHealth()), player.getHealth() - loss));
        level.broadcastDamageEvent(player, level.damageSources().magic());
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2, 1.3F);
        announce(level, player.position(), Component.translatable("message.sporeaddon.doppelganger.born", player.getGameProfile().getName(),
                AddonConfig.HUNT_SECONDS.get()).withStyle(ChatFormatting.DARK_RED));
        return doppelganger;
    }

    /** Either the whole world evolves, or the doppelganger takes root where it stands. */
    public static void onPlayerDeath(ServerPlayer player, @Nullable Entity killer) {
        MinecraftServer server = player.server;
        AlphaDoppelganger doppelganger = findDoppelganger(server, player.getUUID());
        if (leadsToGlobalEvolution(Symbiosis.get(player), killer, player.serverLevel().getLevelData().isHardcore())) {
            if (doppelganger != null) doppelganger.wither();
            GlobalEvolution.start(server);
        } else if (doppelganger != null) {
            doppelganger.root();
        }
    }

    @Nullable
    public static AlphaDoppelganger findDoppelganger(MinecraftServer server, UUID player) {
        UUID id = ControlData.get(server).hunterOf(player);
        if (id == null) return null;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof AlphaDoppelganger doppelganger) return doppelganger;
        }
        return null;
    }

    static void announce(ServerLevel level, Vec3 pos, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(pos) <= ANNOUNCE_DISTANCE) player.sendSystemMessage(message);
        }
    }
}
