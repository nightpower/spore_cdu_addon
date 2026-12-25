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
}
