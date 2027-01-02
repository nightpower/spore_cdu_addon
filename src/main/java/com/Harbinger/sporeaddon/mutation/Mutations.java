package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Entry point for reading mutations and for everything a player may do in the tree. */
public final class Mutations {
    public enum Result { OK, NOT_SYMBIOTE, MAX_LEVEL, PARENT_LOCKED, NOT_ENOUGH_DNA }

    private Mutations() {}

    public static MutationState state(Player player) {
        return player.getData(AddonAttachments.MUTATIONS.get());
    }

    public static void setState(ServerPlayer player, MutationState state) {
        player.setData(AddonAttachments.MUTATIONS.get(), state);
        syncState(player);
    }

    static void syncState(ServerPlayer player) {
        if (player.connection != null) PacketDistributor.sendToPlayer(player, new MutationNetwork.StateSync(state(player)));
    }

    /** Level that currently has an effect: 0 while locked, switched off or while the player is not a symbiote. */
    public static int level(Player player, Mutation mutation) {
        SymbiosisData data = Symbiosis.get(player);
        if (!data.symbiote()) return 0;
        int level = Math.min(data.mutationLevel(mutation.id), mutation.maxLevel);
        if (level <= 0 || state(player).disabled().contains(mutation.id)) return 0;
        return mutation == Mutation.CHITIN && shedFor(player) > 0 ? 0 : level;
    }

    /** Ticks until the chitin that a hunger burst has blown off grows back. */
    public static long shedFor(Player player) {
        return state(player).remaining(MutationAbilities.CHITIN_SHED, player.level().getGameTime());
    }

    public static boolean has(Player player, Mutation mutation) {
        return level(player, mutation) > 0;
    }

    /** Whether the next level can be bought. Also used by the screen, but only the server's answer counts. */
    public static Result check(SymbiosisData data, Mutation mutation) {
        if (!data.symbiote()) return Result.NOT_SYMBIOTE;
        int level = data.mutationLevel(mutation.id);
        if (level >= mutation.maxLevel) return Result.MAX_LEVEL;
        if (missing(data, mutation) != null) return Result.PARENT_LOCKED;
        return data.dna(mutation.branch) < mutation.cost(level + 1) ? Result.NOT_ENOUGH_DNA : Result.OK;
    }

    /** The first mutation that still has to grow before this one can, null if nothing is in the way. */
    @Nullable
    public static Mutation missing(SymbiosisData data, Mutation mutation) {
        if (mutation.parent != null && data.mutationLevel(mutation.parent.id) < mutation.parentLevel()) return mutation.parent;
        for (Mutation other : mutation.alsoNeeds()) if (data.mutationLevel(other.id) < other.maxLevel) return other;
        return null;
    }

    /** Buys one level. */
    public static Result unlock(ServerPlayer player, Mutation mutation) {
        SymbiosisData data = Symbiosis.get(player);
        Result result = check(data, mutation);
        if (result != Result.OK) return result;
        int level = data.mutationLevel(mutation.id) + 1;
        Symbiosis.set(player, data.withDna(mutation.branch, data.dna(mutation.branch) - mutation.cost(level))
                .withMutation(mutation.id, level));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 1, 0.8F);
        return result;
    }

    public static void toggle(ServerPlayer player, Mutation mutation) {
        if (!mutation.toggleable || Symbiosis.get(player).mutationLevel(mutation.id) <= 0) return;
        MutationState state = state(player);
        boolean turnOff = !state.disabled().contains(mutation.id);
        setState(player, state.withDisabled(mutation.id, turnOff));
        player.displayClientMessage(Component.translatable(
                turnOff ? "message.sporeaddon.mutation.off" : "message.sporeaddon.mutation.on", mutation.title()), true);
    }

    public static void toggleCleaver(ServerPlayer player) {
        if (!has(player, Mutation.CLEAVER_ARM)) return;
        MutationState state = state(player);
        setState(player, state.withCleaver(!state.cleaver()));
        if (!state.cleaver()) com.Harbinger.sporeaddon.mutation.skill.OreSense.putAway(player);
        player.level().playSound(null, player.blockPosition(),
                state.cleaver() ? SoundEvents.SLIME_SQUISH : SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1, 0.6F);
        if (!state.cleaver() && !player.getMainHandItem().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.cleaver.free_hand"), true);
        }
    }

    /** The arm is a cleaver right now. An item in the hand takes its place until the hand is free again. */
    public static boolean isCleaverOut(Player player) {
        return state(player).cleaver() && player.getMainHandItem().isEmpty() && has(player, Mutation.CLEAVER_ARM);
    }

    public static boolean isMasked(Player player) {
        return state(player).remaining(MutationAbilities.PHEROMONES_ACTIVE, player.level().getGameTime()) > 0
                && has(player, Mutation.PHEROMONES);
    }

    /** Turns one absorbed mob into DNA of the branch the player picked. */
    public static boolean choose(ServerPlayer player, DnaBranch branch) {
        MutationState state = state(player);
        if (branch == DnaBranch.ABSORPTION || state.choices() <= 0 || !has(player, Mutation.ABSORPTION_CONTROL)) return false;
        setState(player, state.withChoices(state.choices() - 1));
        SymbiosisData data = Symbiosis.get(player);
        Symbiosis.set(player, data.withDna(branch, data.dna(branch) + MutationConfig.TENTACLE_DNA.get()));
        return true;
    }
}
