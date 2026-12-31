package com.sarous.invinciblemod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD
)
public class ClientFlightKeyMappings {

    public static final KeyMapping AUTO_RUN =
            new KeyMapping(
                    "Invincible: Auto Run (Flying)",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_GRAVE_ACCENT,
                    "key.categories.misc"
            );

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(AUTO_RUN);
    }
}