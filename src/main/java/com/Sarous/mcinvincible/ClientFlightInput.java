
package com.sarous.mcinvincible;

/**
 * Flight input is handled by Minecraft's native creative-flight controller.
 *
 * Native behavior:
 * - Double-tap jump: toggle flight.
 * - Jump: ascend.
 * - Sneak: descend.
 * - WASD: horizontal movement.
 * - No movement input: hover.
 *
 * Do not send FlightTogglePayload from this class.
 *
 * Sending a second toggle packet would conflict with Minecraft's
 * native double-tap flight handling.
 */
public final class ClientFlightInput {

    private ClientFlightInput() {
    }
}
