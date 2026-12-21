
package com.sarous.invinciblemod;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class Network {

    public static void register(RegisterPayloadHandlersEvent event) {

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] Network.register called"
        );

        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(
                FlightTogglePayload.TYPE,
                FlightTogglePayload.STREAM_CODEC,
                FlightTogglePayload::handle
        );

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] FlightTogglePayload registered"
        );

        registrar.playToClient(
                StrengthSyncPayload.TYPE,
                StrengthSyncPayload.STREAM_CODEC,
                StrengthSyncPayload::handle
        );

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] StrengthSyncPayload registered"
        );

        registrar.playToClient(
                FlightDistanceSyncPayload.TYPE,
                FlightDistanceSyncPayload.STREAM_CODEC,
                FlightDistanceSyncPayload::handle
        );

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] FlightDistanceSyncPayload registered"
        );

        registrar.playToClient(
                StaminaSyncPayload.TYPE,
                StaminaSyncPayload.STREAM_CODEC,
                StaminaSyncPayload::handle
        );

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] StaminaSyncPayload registered"
        );
    }
}
