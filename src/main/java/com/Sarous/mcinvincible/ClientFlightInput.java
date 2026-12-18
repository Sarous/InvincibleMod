package com.sarous.mcinvincible;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = InvincibleMod.MODID, value = Dist.CLIENT)
public class ClientFlightInput {

    private static final double DOUBLE_JUMP_WINDOW_SECONDS = 0.35;
    private static boolean wasJumping = false;
    private static boolean wasOnGround = true;
    private static long lastGroundJumpNanos = 0L;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        boolean onGroundNow = player.onGround();

        boolean jumpingNow = mc.options.keyJump.isDown();
        boolean jumpPressed = jumpingNow && !wasJumping;
        wasJumping = jumpingNow;

        if (jumpPressed) {
            long now = System.nanoTime();

            if (wasOnGround || onGroundNow) {
                // Treat this as a ground jump — the player was on the ground
                // on the previous tick, or is on the ground now.
                lastGroundJumpNanos = now;
                InvincibleMod.LOGGER.info(
                        "[MCInvincible] Ground jump recorded (onGroundNow={}, wasOnGround={})",
                        onGroundNow, wasOnGround);
            } else {
                double elapsed = (now - lastGroundJumpNanos) / 1_000_000_000.0;
                if (elapsed <= DOUBLE_JUMP_WINDOW_SECONDS) {
                    InvincibleMod.LOGGER.info(
                            "[MCInvincible] Double-jump FIRING (elapsed={}s)", elapsed);
                    PacketDistributor.sendToServer(new FlightTogglePayload());
                    lastGroundJumpNanos = 0L;
                } else {
                    InvincibleMod.LOGGER.info(
                            "[MCInvincible] Airborne press too late (elapsed={}s, wasOnGround={})",
                            elapsed, wasOnGround);
                }
            }
        }

        wasOnGround = onGroundNow;
    }
}