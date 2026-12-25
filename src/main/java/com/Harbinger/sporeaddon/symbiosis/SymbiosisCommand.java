package com.Harbinger.sporeaddon.symbiosis;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /symbiosis get|set|overload, for operators and testing. */
public final class SymbiosisCommand {
    private SymbiosisCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("symbiosis").requires(source -> source.hasPermission(2))
                .then(Commands.literal("get").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    ServerPlayer player = EntityArgument.getPlayer(context, "player");
                    SymbiosisData data = Symbiosis.get(player);
                    context.getSource().sendSuccess(() -> Component.translatable("commands.sporeaddon.symbiosis.get",
                            player.getDisplayName(), data.symbiote(), Math.round(data.overload())), false);
                    return data.symbiote() ? 1 : 0;
                })))
                .then(Commands.literal("set").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("value", BoolArgumentType.bool()).executes(context -> {
                            var players = EntityArgument.getPlayers(context, "players");
                            boolean value = BoolArgumentType.getBool(context, "value");
                            for (ServerPlayer player : players) {
                                Symbiosis.set(player, Symbiosis.get(player).withSymbiote(value));
                            }
                            context.getSource().sendSuccess(() -> Component.translatable("commands.sporeaddon.symbiosis.set", players.size()), true);
                            return players.size();
                        }))))
                .then(Commands.literal("dna").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("branch", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((context, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(DnaBranch.values()).map(DnaBranch::getSerializedName), builder))
                                .then(Commands.argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1_000_000, 1_000_000))
                                        .executes(SymbiosisCommand::giveDna)))))
                .then(Commands.literal("overload").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("percent", FloatArgumentType.floatArg(0, 100)).executes(context -> {
                            var players = EntityArgument.getPlayers(context, "players");
                            float percent = FloatArgumentType.getFloat(context, "percent");
                            for (ServerPlayer player : players) {
                                Symbiosis.set(player, Symbiosis.get(player).withOverload(percent));
                            }
                            context.getSource().sendSuccess(() -> Component.translatable("commands.sporeaddon.symbiosis.overload", players.size()), true);
                            return players.size();
                        })))));
    }

    /** Adds DNA of one branch, a negative amount takes it away. */
    private static int giveDna(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String name = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "branch");
        DnaBranch branch = java.util.Arrays.stream(DnaBranch.values()).filter(value -> value.getSerializedName().equals(name)).findFirst().orElse(null);
        if (branch == null) {
            context.getSource().sendFailure(Component.translatable("commands.sporeaddon.symbiosis.unknown_branch", name));
            return 0;
        }
        var players = EntityArgument.getPlayers(context, "players");
        int amount = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "amount");
        for (ServerPlayer player : players) {
            SymbiosisData data = Symbiosis.get(player);
            Symbiosis.set(player, data.withDna(branch, Math.max(0, data.dna(branch) + amount)));
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.sporeaddon.symbiosis.dna",
                amount, Component.translatable("branch.sporeaddon." + name), players.size()), true);
        return players.size();
    }
}
