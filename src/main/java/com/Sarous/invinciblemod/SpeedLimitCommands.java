
package com.sarous.invinciblemod;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.GAME
)
public final class SpeedLimitCommands {

    private static final double MIN_SPEED_LIMIT = 0.1;
    private static final double MAX_SPEED_LIMIT = 100.0;
    private static final double DISABLED_VALUE = -1.0;

    private SpeedLimitCommands() {
    }

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {

        event.getDispatcher().register(
                Commands.literal("invincible")
                        .then(
                                Commands.literal("speedlimit")
                                        .executes(SpeedLimitCommands::displaySpeedLimits)
                                        .then(
                                                Commands.literal("walk")
                                                        .then(
                                                                Commands.argument(
                                                                        "value",
                                                                        DoubleArgumentType.doubleArg(
                                                                                DISABLED_VALUE,
                                                                                MAX_SPEED_LIMIT
                                                                        )
                                                                ).executes(context ->
                                                                        setWalkLimit(
                                                                                context,
                                                                                DoubleArgumentType.getDouble(
                                                                                        context,
                                                                                        "value"
                                                                                )
                                                                        )
                                                                )
                                                        )
                                        )
                                        .then(
                                                Commands.literal("sprint")
                                                        .then(
                                                                Commands.argument(
                                                                        "value",
                                                                        DoubleArgumentType.doubleArg(
                                                                                DISABLED_VALUE,
                                                                                MAX_SPEED_LIMIT
                                                                        )
                                                                ).executes(context ->
                                                                        setSprintLimit(
                                                                                context,
                                                                                DoubleArgumentType.getDouble(
                                                                                        context,
                                                                                        "value"
                                                                                )
                                                                        )
                                                                )
                                                        )
                                        )
                        )
        );
    }

    private static int displaySpeedLimits(
            CommandContext<CommandSourceStack> context
    ) {

        double walkLimit = ClientConfig.WALK_CAP.get();
        double sprintLimit = ClientConfig.SPRINT_CAP.get();

        context.getSource().sendSuccess(
                () -> Component.literal(
                        "=== Flight Speed Limits ===\n"
                                + "Walk: " + formatLimit(walkLimit) + "\n"
                                + "Sprint: " + formatLimit(sprintLimit)
                ),
                false
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int setWalkLimit(
            CommandContext<CommandSourceStack> context,
            double value
    ) {

        if (!isValidLimit(value)) {
            return reportInvalidLimit(context);
        }

        try {
            ClientConfig.WALK_CAP.set(value);
            ClientConfig.SPEC.save();
        } catch (RuntimeException exception) {
            return reportSaveFailure(context, "Walk", exception);
        }

        context.getSource().sendSuccess(
                () -> Component.literal(
                        "Walk flight speed limit set to " + formatLimit(value) + "."
                ),
                false
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int setSprintLimit(
            CommandContext<CommandSourceStack> context,
            double value
    ) {

        if (!isValidLimit(value)) {
            return reportInvalidLimit(context);
        }

        try {
            ClientConfig.SPRINT_CAP.set(value);
            ClientConfig.SPEC.save();
        } catch (RuntimeException exception) {
            return reportSaveFailure(context, "Sprint", exception);
        }

        context.getSource().sendSuccess(
                () -> Component.literal(
                        "Sprint flight speed limit set to " + formatLimit(value) + "."
                ),
                false
        );

        return Command.SINGLE_SUCCESS;
    }

    private static boolean isValidLimit(double value) {

        return value == DISABLED_VALUE
                || (value >= MIN_SPEED_LIMIT && value <= MAX_SPEED_LIMIT);
    }

    private static int reportInvalidLimit(
            CommandContext<CommandSourceStack> context
    ) {

        context.getSource().sendFailure(
                Component.literal(
                        "Invalid speed limit. Use -1 to disable the limit, "
                                + "or a value between 0.1 and 100.0 blocks per second."
                )
        );

        return 0;
    }

    private static int reportSaveFailure(
            CommandContext<CommandSourceStack> context,
            String limitName,
            RuntimeException exception
    ) {

        context.getSource().sendFailure(
                Component.literal(
                        limitName + " speed limit was changed in memory, "
                                + "but the client configuration could not be saved: "
                                + exception.getMessage()
                )
        );

        return 0;
    }

    private static String formatLimit(double value) {

        if (value == DISABLED_VALUE) {
            return "Disabled";
        }

        return value + " blocks/second";
    }
}
