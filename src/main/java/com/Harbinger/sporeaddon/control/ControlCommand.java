package com.Harbinger.sporeaddon.control;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /sporecontrol birth|root|nest|evolution|forget, for operators and testing without waiting. */
public final class ControlCommand {
    private ControlCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sporecontrol").requires(source -> source.hasPermission(2))
                .then(Commands.literal("birth").then(Commands.argument("player", EntityArgument.player()).executes(context ->
                        report(context.getSource(), LossOfControl.giveBirth(EntityArgument.getPlayer(context, "player")) != null))))
                .then(Commands.literal("root").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    var doppelganger = LossOfControl.findDoppelganger(context.getSource().getServer(),
                            EntityArgument.getPlayer(context, "player").getUUID());
                    if (doppelganger != null) doppelganger.root();
                    return report(context.getSource(), doppelganger != null);
                })))
                .then(Commands.literal("nest").executes(context -> report(context.getSource(), SuperNestHeart.grow(
                        context.getSource().getLevel(), BlockPos.containing(context.getSource().getPosition()), 1) != null)))
                // Frees the nest limit if a region with a nest was deleted
                .then(Commands.literal("forget").executes(context -> {
                    ControlData.get(context.getSource().getServer()).forgetAll();
                    return report(context.getSource(), true);
                }))
                .then(Commands.literal("evolution")
                        .then(Commands.literal("start").executes(context -> {
                            GlobalEvolution.start(context.getSource().getServer());
                            return report(context.getSource(), true);
                        }))
                        .then(Commands.literal("stop").executes(context -> {
                            GlobalEvolution.stop(context.getSource().getServer());
                            return report(context.getSource(), true);
                        }))));
    }

    private static int report(CommandSourceStack source, boolean done) {
        if (done) source.sendSuccess(() -> Component.translatable("commands.sporeaddon.control.done"), true);
        else source.sendFailure(Component.translatable("commands.sporeaddon.control.failed"));
        return done ? 1 : 0;
    }
}
