package com.sarous.invinciblemod;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        bus = EventBusSubscriber.Bus.GAME
)
public class FlightPoseHandler {

    private static final Pose FLIGHT_POSE = Pose.FALL_FLYING;

    /**
     * Synchronizes the forced pose with the player's flight ability.
     *
     * Called on both client and server.
     */
    public static void synchronizeForcedPose(Player player) {

        // Creative and Spectator must retain vanilla poses.
        if (player.isCreative() || player.isSpectator()) {

            // Release the pose previously imposed by this mod.
            if (player.getForcedPose() == FLIGHT_POSE) {
                player.setForcedPose(null);
            }

            return;
        }

        if (player.getAbilities().flying) {

            // Already using our forced flight pose.
            if (player.getForcedPose() == FLIGHT_POSE) {
                return;
            }

            // Do not override another mod's forced pose.
            if (player.getForcedPose() != null) {
                return;
            }

            // Calculate the actual FALL_FLYING bounding box.
            AABB flightBox = player.getDimensions(FLIGHT_POSE)
                    .makeBoundingBox(player.position());

            // Verify that the smaller flight dimensions fit.
            if (!player.level().noCollision(player, flightBox)) {
                return;
            }

            // Force the flight pose.
            player.setForcedPose(FLIGHT_POSE);

            // Apply the pose immediately, refreshing dimensions.
            player.setPose(FLIGHT_POSE);

        } else {

            // Release our forced pose when flight ends.
            if (player.getForcedPose() == FLIGHT_POSE) {
                player.setForcedPose(null);
            }
        }
    }

    /**
     * Server-side enforcement.
     *
     * Also handles automatic flight shutdown from stamina depletion.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {

        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        synchronizeForcedPose(player);
    }
}