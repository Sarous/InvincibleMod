package com.sarous.invinciblemod;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class Network {

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(
                FlightTogglePayload.TYPE,
                FlightTogglePayload.STREAM_CODEC,
                FlightTogglePayload::handle
        );

        registrar.playToServer(
                FlightInputMovementPayload.TYPE,
                FlightInputMovementPayload.STREAM_CODEC,
                FlightInputMovementPayload::handle
        );

        registrar.playToClient(
                StrengthSyncPayload.TYPE,
                StrengthSyncPayload.STREAM_CODEC,
                StrengthSyncPayload::handle
        );

        registrar.playToClient(
                FlightDistanceSyncPayload.TYPE,
                FlightDistanceSyncPayload.STREAM_CODEC,
                FlightDistanceSyncPayload::handle
        );

        registrar.playToClient(
                StaminaSyncPayload.TYPE,
                StaminaSyncPayload.STREAM_CODEC,
                StaminaSyncPayload::handle
        );
    }
}
