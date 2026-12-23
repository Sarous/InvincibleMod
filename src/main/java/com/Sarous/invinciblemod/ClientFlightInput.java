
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

@EventBusSubscriber(modid = InvincibleMod.MODID, value = Dist.CLIENT)
public class ClientFlightInput {

    private static final float ACCEL = 0.02f;
    private static final float DECAY = 0.90f;

    private static float forwardSpeed = 0.0f;
    private static float strafeSpeed = 0.0f;
    private static float verticalSpeed = 0.0f;

    // Sprint toggle (only when flying)
    private static boolean flightSprintEnabled = false;
    private static boolean wasSprintKeyDown = false;
    private static boolean autoRunEnabled = false;

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        if (!player.getAbilities().flying) return;

        Input input = event.getInput();

        input.up = false;
        input.down = false;
        input.shiftKeyDown = false;
        input.forwardImpulse = 0.0f;
        input.leftImpulse = 0.0f;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) return;

        // Synchronize the flight pose before processing movement.
        FlightPoseHandler.synchronizeForcedPose(player);

        if (!player.getAbilities().flying) {
        autoRunEnabled = false;
        forwardSpeed = 0.0f;
        strafeSpeed = 0.0f;
        verticalSpeed = 0.0f;
        flightSprintEnabled = false;
        wasSprintKeyDown = false;
        return;
        }

        // Auto-run is only available while flying.
        if (!player.getAbilities().flying) {
            autoRunEnabled = false;
        } else {
            // Toggle auto-run while flying.
            while (ClientFlightKeyMappings.AUTO_RUN.consumeClick()) {
                autoRunEnabled = !autoRunEnabled;
            }

            // Manual forward/backward input cancels auto-run.
            if (mc.options.keyUp.isDown()
                    || mc.options.keyDown.isDown()) {
                autoRunEnabled = false;
            }
        }

        // Toggle flight sprint on sprint key press.
        boolean sprintKeyDown = mc.options.keySprint.isDown();
        boolean sprintKeyPressed = sprintKeyDown && !wasSprintKeyDown;

        wasSprintKeyDown = sprintKeyDown;

        if (sprintKeyPressed) {
            flightSprintEnabled = !flightSprintEnabled;
        }

        // Get synchronized flight progression data.
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        // Maximum speed in blocks per second.
        double skillMaximumSpeed = data.getFlightVelocityMaximum();

        // Convert blocks per second into blocks per tick.
        float maxSpeed = (float) (skillMaximumSpeed / 20.0);

        // Select the soft cap for the current flight mode.
        double configuredCap = flightSprintEnabled
                ? ClientConfig.SPRINT_CAP.get()
                : ClientConfig.WALK_CAP.get();

        // Negative values disable the soft cap.
        float cap = configuredCap < 0
                ? maxSpeed
                : Math.min((float) (configuredCap / 20.0), maxSpeed);

        // Forward throttle (W/S/Auto-run); Treat auto-run as a continuously held forward key.
        boolean forwardInput =
                mc.options.keyUp.isDown() || autoRunEnabled;

        if (forwardInput) {
            forwardSpeed += ACCEL;
        } else if (mc.options.keyDown.isDown()) {
            forwardSpeed -= ACCEL;
        } else {
            forwardSpeed *= DECAY;
        }

        if (Math.abs(forwardSpeed) < 0.001f) {
            forwardSpeed = 0.0f;
        }

        // Strafe throttle (D/A).
        if (mc.options.keyRight.isDown()) {
            strafeSpeed += ACCEL;
        } else if (mc.options.keyLeft.isDown()) {
            strafeSpeed -= ACCEL;
        } else {
            strafeSpeed *= DECAY;
        }

        if (Math.abs(strafeSpeed) < 0.001f) {
            strafeSpeed = 0.0f;
        }

        // Vertical throttle (Space/Shift).
        if (mc.options.keyJump.isDown()) {
            verticalSpeed += ACCEL;
        } else if (mc.options.keyShift.isDown()) {
            verticalSpeed -= ACCEL;
        } else {
            verticalSpeed *= DECAY;
        }

        if (Math.abs(verticalSpeed) < 0.001f) {
            verticalSpeed = 0.0f;
        }

        // Apply per-axis speed limits.
        forwardSpeed = Math.max(-cap, Math.min(cap, forwardSpeed));
        strafeSpeed = Math.max(-cap, Math.min(cap, strafeSpeed));
        verticalSpeed = Math.max(-cap, Math.min(cap, verticalSpeed));

        Vec3 look = player.getLookAngle();

        double yawRad = Math.toRadians(player.getYRot());

        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double dx = look.x * forwardSpeed + rightX * strafeSpeed;
        double dz = look.z * forwardSpeed + rightZ * strafeSpeed;
        double dy = look.y * forwardSpeed + verticalSpeed;

        // Horizontal magnitude cap.
        double hm = Math.sqrt(dx * dx + dz * dz);

        if (hm > cap && hm > 1e-6) {
            double scale = cap / hm;

            dx *= scale;
            dz *= scale;
        }

        // Vertical cap.
        dy = Math.max(-cap, Math.min(cap, dy));

        // Cancel vanilla's additional upward creative-flight input.
        // Keep the jump input intact so native flight toggling still works.
        if (mc.options.keyJump.isDown()) {
            dy -= player.getAbilities().getFlyingSpeed() * 3.0;
        }

        // Let Minecraft handle collision resolution.
        player.setDeltaMovement(dx, dy, dz);
    }
}
