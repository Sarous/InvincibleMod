
package com.sarous.mcinvincible;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class Network {

    public static void register(RegisterPayloadHandlersEvent event) {

        InvincibleMod.LOGGER.info(
                "[MCInvincible] Network.register called"
        );

        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(
                FlightTogglePayload.TYPE,
                FlightTogglePayload.STREAM_CODEC,
                FlightTogglePayload::handle
        );

        InvincibleMod.LOGGER.info(
                "[MCInvincible] FlightTogglePayload registered"
        );
    }
}
