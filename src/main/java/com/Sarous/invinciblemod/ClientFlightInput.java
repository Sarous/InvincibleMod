package com.sarous.invinciblemod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = InvincibleMod.MODID, value = Dist.CLIENT)
public class ClientFlightInput {

    private static final float ACCELERATION = 0.02f;
    private static final float SPEED_DECAY = 0.90f;

    private static float forwardSpeed = 0.0f;
    private static float strafeSpeed = 0.0f;
    private static float verticalSpeed = 0.0f;

    private static boolean flightSprintEnabled = false;
    private static boolean wasSprintKeyDown = false;
    private static boolean autoRunEnabled = false;

    private static boolean wasInCreativeOrSpectator = false;

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }

        // Never intercept vanilla Creative or Spectator movement.
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        if (!player.getAbilities().flying) {
            return;
        }

        Input input = event.getInput();
        input.up = false;
        input.down = false;
        input.shiftKeyDown = false;
        input.forwardImpulse = 0.0f;
        input.leftImpulse = 0.0f;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;

        if (player == null) {
            return;
        }

        FlightPoseHandler.synchronizeForcedPose(player);

        // Creative and Spectator use vanilla flight exclusively.
        if (player.isCreative() || player.isSpectator()) {
            autoRunEnabled = false;
            forwardSpeed = 0.0f;
            strafeSpeed = 0.0f;
            verticalSpeed = 0.0f;
            flightSprintEnabled = false;
            wasSprintKeyDown = false;

            // Clear any previously reported custom flight movement
            // when entering Creative or Spectator mode.
            if (!wasInCreativeOrSpectator) {
                PacketDistributor.sendToServer(
                        new FlightInputMovementPayload(0.0, 0.0, 0.0)
                );
            }

            wasInCreativeOrSpectator = true;
            return;
        }

        wasInCreativeOrSpectator = false;

        if (!player.getAbilities().flying) {
            autoRunEnabled = false;
            forwardSpeed = 0.0f;
            strafeSpeed = 0.0f;
            verticalSpeed = 0.0f;
            flightSprintEnabled = false;
            wasSprintKeyDown = false;

            PacketDistributor.sendToServer(
                    new FlightInputMovementPayload(0.0, 0.0, 0.0)
            );
            return;
        }

        // Auto-run is only available while flying.
        while (ClientFlightKeyMappings.AUTO_RUN.consumeClick()) {
            autoRunEnabled = !autoRunEnabled;
        }

        // Manual forward/backward input cancels auto-run.
        if (minecraft.options.keyUp.isDown()
                || minecraft.options.keyDown.isDown()) {
            autoRunEnabled = false;
        }

        // Toggle flight sprint on sprint-key press.
        boolean sprintKeyDown = minecraft.options.keySprint.isDown();
        boolean sprintKeyPressed = sprintKeyDown && !wasSprintKeyDown;

        wasSprintKeyDown = sprintKeyDown;

        if (sprintKeyPressed) {
            flightSprintEnabled = !flightSprintEnabled;
        }

        InvinciblePlayerData playerData =
                player.getData(ModAttachments.PLAYER_DATA.get());

        // Maximum biological speed, in blocks per second.
        double skillMaximumSpeed = playerData.getFlightVelocityMaximum();

        // Convert blocks per second into blocks per tick.
        float maximumSpeedPerTick = (float) (skillMaximumSpeed / 20.0);

        double configuredSpeedCap = flightSprintEnabled
                ? ClientConfig.SPRINT_CAP.get()
                : ClientConfig.WALK_CAP.get();

        // Negative values disable the configured soft cap.
        float speedCap = configuredSpeedCap < 0.0
                ? maximumSpeedPerTick
                : Math.min(
                        (float) (configuredSpeedCap / 20.0),
                        maximumSpeedPerTick
                );

        boolean forwardInput =
                minecraft.options.keyUp.isDown() || autoRunEnabled;

        if (forwardInput) {
            forwardSpeed += ACCELERATION;
        } else if (minecraft.options.keyDown.isDown()) {
            forwardSpeed -= ACCELERATION;
        } else {
            forwardSpeed *= SPEED_DECAY;
        }

        if (Math.abs(forwardSpeed) < 0.001f) {
            forwardSpeed = 0.0f;
        }

        if (minecraft.options.keyRight.isDown()) {
            strafeSpeed += ACCELERATION;
        } else if (minecraft.options.keyLeft.isDown()) {
            strafeSpeed -= ACCELERATION;
        } else {
            strafeSpeed *= SPEED_DECAY;
        }

        if (Math.abs(strafeSpeed) < 0.001f) {
            strafeSpeed = 0.0f;
        }

        if (minecraft.options.keyJump.isDown()) {
            verticalSpeed += ACCELERATION;
        } else if (minecraft.options.keyShift.isDown()) {
            verticalSpeed -= ACCELERATION;
        } else {
            verticalSpeed *= SPEED_DECAY;
        }

        if (Math.abs(verticalSpeed) < 0.001f) {
            verticalSpeed = 0.0f;
        }

        forwardSpeed = clamp(forwardSpeed, -speedCap, speedCap);
        strafeSpeed = clamp(strafeSpeed, -speedCap, speedCap);
        verticalSpeed = clamp(verticalSpeed, -speedCap, speedCap);

        Vec3 lookDirection = player.getLookAngle();
        double yawRadians = Math.toRadians(player.getYRot());

        double rightX = -Math.cos(yawRadians);
        double rightZ = -Math.sin(yawRadians);

        double movementX =
                lookDirection.x * forwardSpeed + rightX * strafeSpeed;

        double movementZ =
                lookDirection.z * forwardSpeed + rightZ * strafeSpeed;

        double movementY =
                lookDirection.y * forwardSpeed + verticalSpeed;

        // Apply the horizontal magnitude cap.
        double horizontalMagnitude =
                Math.sqrt(movementX * movementX + movementZ * movementZ);

        if (horizontalMagnitude > speedCap && horizontalMagnitude > 1.0e-6) {
            double horizontalScale = speedCap / horizontalMagnitude;
            movementX *= horizontalScale;
            movementZ *= horizontalScale;
        }

        movementY = Math.max(-speedCap, Math.min(movementY, speedCap));

        // Cancel vanilla's additional upward creative-flight input.
        // Keep the jump input intact so native flight toggling still works.
        if (minecraft.options.keyJump.isDown()) {
            movementY -= player.getAbilities().getFlyingSpeed() * 3.0;
        }

        // This is the movement vector produced by the flight controller.
        // It is reported separately from the player's total displacement.
        Vec3 flightInputMovement =
                new Vec3(movementX, movementY, movementZ);

        player.setDeltaMovement(flightInputMovement);

        PacketDistributor.sendToServer(
                new FlightInputMovementPayload(
                        flightInputMovement.x,
                        flightInputMovement.y,
                        flightInputMovement.z
                )
        );
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}