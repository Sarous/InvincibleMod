
package com.sarous.invinciblemod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        bus = EventBusSubscriber.Bus.GAME
)
public class StaminaSyncEvents {

    private static final Map<UUID, Float> LAST_SYNCED_STAMINA =
            new HashMap<>();

    private static final Map<UUID, Integer> SYNC_PACKET_COUNTS =
            new HashMap<>();

    private static final Map<UUID, Integer> DIAGNOSTIC_TICKS =
            new HashMap<>();

    private static void syncStamina(ServerPlayer player, String reason) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        float stamina = data.stamina;

        PacketDistributor.sendToPlayer(
                player,
                new StaminaSyncPayload(stamina)
        );

        LAST_SYNCED_STAMINA.put(player.getUUID(), stamina);

        int packetCount = SYNC_PACKET_COUNTS.merge(
                player.getUUID(),
                1,
                Integer::sum
        );

        if (!"tick".equals(reason) || packetCount % 20 == 0) {
            InvincibleMod.LOGGER.info(
                    "[STAMINA-SYNC-SERVER] sent player={} reason={} stamina={} packetCount={}",
                    player.getName().getString(),
                    reason,
                    stamina,
                    packetCount
            );
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncStamina(player, "login");
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncStamina(player, "respawn");
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();

        LAST_SYNCED_STAMINA.remove(id);
        SYNC_PACKET_COUNTS.remove(id);
        DIAGNOSTIC_TICKS.remove(id);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        float currentStamina = data.stamina;

        Float lastSynced =
                LAST_SYNCED_STAMINA.get(player.getUUID());

        int diagnosticTick = DIAGNOSTIC_TICKS.merge(
                player.getUUID(),
                1,
                Integer::sum
        );

        if (diagnosticTick >= 20) {
            DIAGNOSTIC_TICKS.put(player.getUUID(), 0);

            InvincibleMod.LOGGER.info(
                    "[STAMINA-SYNC-CHECK] player={} current={} lastSent={}",
                    player.getName().getString(),
                    currentStamina,
                    lastSynced
            );
        }

        if (lastSynced == null
                || Float.floatToIntBits(currentStamina)
                != Float.floatToIntBits(lastSynced)) {

            syncStamina(player, "tick");
        }
    }
}
