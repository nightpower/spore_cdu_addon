package com.Harbinger.sporeaddon.control;

import com.Harbinger.Spore.Sentities.BaseEntities.EvolvedInfected;
import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.Sentities.EvolvingInfected;
import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.SConfig;
import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Pushes every loaded Spore mob to its final form. The mobs evolve through Spore's own code: they only get the kills
 * and the age it asks for, so Spore's evolution lists and hyper forms stay in charge.
 */
public final class GlobalEvolution {
    private static final int SECOND = 20;

    private GlobalEvolution() {}

    public static void start(MinecraftServer server) {
        ControlData.get(server).startEvolution(AddonConfig.GLOBAL_EVOLUTION_MINUTES.get() * 60 * SECOND);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(Component.translatable("message.sporeaddon.global_evolution.start").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            player.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1, 0.5F);
        }
    }

    public static void stop(MinecraftServer server) {
        ControlData.get(server).stopEvolution();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.sporeaddon.global_evolution.end").withStyle(ChatFormatting.GRAY), false);
    }

    static void tick(MinecraftServer server) {
        ControlData data = ControlData.get(server);
        if (!data.isEvolving()) return;
        if (!AddonConfig.GLOBAL_EVOLUTION_ENABLED.get()) {
            stop(server);
            return;
        }
        data.countDownEvolution();
        if (!data.isEvolving()) {
            stop(server);
            return;
        }
        if (server.getTickCount() % SECOND != 0) return;
        for (ServerLevel level : server.getAllLevels()) wave(level);
    }

    /** Evolution creates new mobs, so only a few of them change per second. */
    private static void wave(ServerLevel level) {
        List<Entity> mobs = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Infected || entity instanceof Mound) mobs.add(entity);
        }
        int left = AddonConfig.GLOBAL_EVOLUTION_MOBS_PER_SECOND.get();
        for (Entity mob : mobs) {
            if (left <= 0) return;
            if (advance(mob)) left--;
        }
    }

    /** Returns false if the mob is already ready for its next form or has none. */
    public static boolean advance(Entity entity) {
        if (entity instanceof Mound mound) {
            if (mound.getAge() >= mound.getMaxAge()) return false;
            mound.setAge(mound.getAge() + 1);
            mound.setHealth(mound.getMaxHealth());
            return true;
        }
        if (!(entity instanceof Infected infected) || !(entity instanceof EvolvingInfected)) return false;
        // Enough for both steps: the points move on to the next form
        int kills = Math.max(SConfig.SERVER.min_kills.get(), SConfig.SERVER.min_kills_hyper.get());
        int age = infected instanceof EvolvedInfected ? SConfig.SERVER.evolution_age_hyper.get() : SConfig.SERVER.evolution_age_human.get();
        if (infected.getEvoPoints() >= kills && infected.getEvolutionCoolDown() >= age) return false;
        infected.setEvoPoints(Math.max(kills, infected.getEvoPoints()));
        infected.setEvolution(Math.max(age, infected.getEvolutionCoolDown()));
        return true;
    }
}
