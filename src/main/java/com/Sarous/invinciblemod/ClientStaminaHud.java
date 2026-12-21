
package com.sarous.invinciblemod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public class ClientStaminaHud {

    private static final ResourceLocation HEART_CONTAINER =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "hud/heart/container"
            );

    private static final ResourceLocation HEART_FULL =
            ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "hud/heart/bluefull"
            );

    private static final ResourceLocation HEART_HALF =
            ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "hud/heart/bluehalf"
            );

    private static final int HEART_COUNT = 10;
    private static final int HEART_SPACING = 8;
    private static final int HEART_SIZE = 9;

    private static int diagnosticFrames = 0;

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null) return;
        if (minecraft.options.hideGui) return;

        if (minecraft.player.isCreative()
                || minecraft.player.isSpectator()) {
            return;
        }

        InvinciblePlayerData data =
                minecraft.player.getData(ModAttachments.PLAYER_DATA.get());

        float rawStamina = data.stamina;

        float stamina = Math.max(
                0.0f,
                Math.min(
                        InvinciblePlayerData.MAX_STAMINA,
                        rawStamina
                )
        );

        // ===== Diagnostics =====

        diagnosticFrames++;

        if (diagnosticFrames >= 60) {
            diagnosticFrames = 0;

            InvincibleMod.LOGGER.info(
                    "[STAMINA-HUD] player={} raw={} displayed={} max={}",
                    minecraft.player.getName().getString(),
                    rawStamina,
                    stamina,
                    InvinciblePlayerData.MAX_STAMINA
            );
        }

        // ===== HUD positioning =====

        GuiGraphics graphics = event.getGuiGraphics();

        int screenWidth =
                minecraft.getWindow().getGuiScaledWidth();

        int screenHeight =
                minecraft.getWindow().getGuiScaledHeight();

        int startX = screenWidth / 2 - 91;
        int y = screenHeight - 59;

        // ===== Draw stamina hearts =====

        for (int i = 0; i < HEART_COUNT; i++) {

            int x = startX + i * HEART_SPACING;

            // Draw empty heart container.
            graphics.blitSprite(
                    HEART_CONTAINER,
                    x,
                    y,
                    HEART_SIZE,
                    HEART_SIZE
            );

            // Determine stamina represented by this heart.
            float heartStamina = stamina - (i * 10.0f);

            // Draw full or half blue heart.
            if (heartStamina >= 10.0f) {

                graphics.blitSprite(
                        HEART_FULL,
                        x,
                        y,
                        HEART_SIZE,
                        HEART_SIZE
                );

            } else if (heartStamina >= 5.0f) {

                graphics.blitSprite(
                        HEART_HALF,
                        x,
                        y,
                        HEART_SIZE,
                        HEART_SIZE
                );
            }
        }
    }
}
