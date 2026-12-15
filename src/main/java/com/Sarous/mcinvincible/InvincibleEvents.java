package com.sarous.mcinvincible;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = InvincibleMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class InvincibleEvents {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        data.strengthXp += 1.0; // TEMPORARY TEST — remove next milestone
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        InvincibleMod.LOGGER.info("[MCInvincible] Login: strengthXp={}", data.strengthXp);
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        InvincibleMod.LOGGER.info("[MCInvincible] Logout: strengthXp={}", data.strengthXp);
    }
}