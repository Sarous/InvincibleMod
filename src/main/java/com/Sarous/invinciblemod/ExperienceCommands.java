
package com.sarous.invinciblemod;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSigningContext;
import net.minecraft.commands.arguments.EntityArgument;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

@EventBusSubscriber(
    modid = InvincibleMod.MODID,
    bus = EventBusSubscriber.Bus.GAME
)
public class ExperienceCommands {

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
            Commands.literal("invincible")
                .requires(source -> source.hasPermission(2))
                .then(
                    Commands.literal("xp")
                        .executes(ExperienceCommands::displayExperience)
                        .then(
                            Commands.literal("set")
                                .then(
                                    Commands.literal("strength")
                                        .then(
                                            Commands.argument(
                                                "value",
                                                DoubleArgumentType.doubleArg(0.0)
                                            ).executes(context ->
                                                setStrengthExperience(
                                                    context,
                                                    DoubleArgumentType.getDouble(context, "value")
                                                )
                                            )
                                        )
                                )
                                .then(
                                    Commands.literal("durability")
                                        .then(
                                            Commands.argument(
                                                "value",
                                                DoubleArgumentType.doubleArg(0.0)
                                            ).executes(context ->
                                                setDurabilityExperience(
                                                    context,
                                                    DoubleArgumentType.getDouble(context, "value")
                                                )
                                            )
                                        )
                                )
                                .then(
                                    Commands.literal("flight_distance")
                                        .then(
                                            Commands.argument(
                                                "value",
                                                DoubleArgumentType.doubleArg(0.0)
                                            ).executes(context ->
                                                setFlightDistance(
                                                    context,
                                                    DoubleArgumentType.getDouble(context, "value")
                                                )
                                            )
                                        )
                                )
                                .then(
                                    Commands.literal("flight_time")
                                        .then(
                                            Commands.argument(
                                                "value",
                                                DoubleArgumentType.doubleArg(0.0)
                                            ).executes(context ->
                                                setFlightTime(
                                                    context,
                                                    DoubleArgumentType.getDouble(context, "value")
                                                )
                                            )
                                        )
                                )
                        )
                )
        );
    }

    private static int displayExperience(
        CommandContext<CommandSourceStack> context
    ) throws CommandSyntaxException {

        ServerPlayer player = context.getSource().getPlayerOrException();

        InvinciblePlayerData data =
            player.getData(ModAttachments.PLAYER_DATA.get());

        context.getSource().sendSuccess(
            () -> Component.literal(
                "=== Invincible Experience ===\n"
                + "Strength: " + data.strengthXp + "\n"
                + "Durability: " + data.durabilityXp + "\n"
                + "Flight Distance: " + data.flightDistance + "\n"
                + "Flight Time: " + data.flightTime
            ),
            false
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int setStrengthExperience(
        CommandContext<CommandSourceStack> context,
        double value
    ) throws CommandSyntaxException {

        ServerPlayer player = context.getSource().getPlayerOrException();

        InvinciblePlayerData data =
            player.getData(ModAttachments.PLAYER_DATA.get());

        data.strengthXp = value;

        PacketDistributor.sendToPlayer(
            player,
            new StrengthSyncPayload(value)
        );

        return reportChange(context, "Strength", value);
    }

    private static int setDurabilityExperience(
        CommandContext<CommandSourceStack> context,
        double value
    ) throws CommandSyntaxException {

        ServerPlayer player = context.getSource().getPlayerOrException();

        InvinciblePlayerData data =
            player.getData(ModAttachments.PLAYER_DATA.get());

        data.durabilityXp = value;

        return reportChange(context, "Durability", value);
    }

    private static int setFlightDistance(
        CommandContext<CommandSourceStack> context,
        double value
    ) throws CommandSyntaxException {

        ServerPlayer player = context.getSource().getPlayerOrException();

        InvinciblePlayerData data =
            player.getData(ModAttachments.PLAYER_DATA.get());

        data.flightDistance = value;

        PacketDistributor.sendToPlayer(
            player,
            new FlightDistanceSyncPayload(value)
        );

        return reportChange(context, "Flight Distance", value);
    }

    private static int setFlightTime(
        CommandContext<CommandSourceStack> context,
        double value
    ) throws CommandSyntaxException {

        ServerPlayer player = context.getSource().getPlayerOrException();

        InvinciblePlayerData data =
            player.getData(ModAttachments.PLAYER_DATA.get());

        data.flightTime = value;

        return reportChange(context, "Flight Time", value);
    }

    private static int reportChange(
        CommandContext<CommandSourceStack> context,
        String experienceName,
        double value
    ) {

        context.getSource().sendSuccess(
            () -> Component.literal(
                experienceName + " experience set to " + value
            ),
            true
        );

        return Command.SINGLE_SUCCESS;
    }
}
