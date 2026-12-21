
package com.sarous.invinciblemod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FlightTogglePayload() implements CustomPacketPayload {

    public static final Type<FlightTogglePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "flight_toggle"
            ));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlightTogglePayload>
            STREAM_CODEC = StreamCodec.unit(new FlightTogglePayload());

    @Override
    public Type<FlightTogglePayload> type() {
        return TYPE;
    }

    public static void handle(
            FlightTogglePayload payload,
            IPayloadContext context) {

        context.enqueueWork(() -> {

            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            InvinciblePlayerData data =
                    player.getData(ModAttachments.PLAYER_DATA.get());

            if (!data.flightUnlocked) {
                InvincibleMod.LOGGER.info(
                        "[InvincibleMod] Flight toggle rejected: flight locked"
                );
                return;
            }

            if (!((IPlayerExtension) player).mayFly()) {
                InvincibleMod.LOGGER.warn(
                        "[InvincibleMod] Flight toggle rejected: mayFly() is false"
                );
                return;
            }

            var abilities = player.getAbilities();

            boolean previousState = abilities.flying;

            // Allow flight to be turned off at any time.
            // Only require stamina when turning flight on.
            if (!previousState && data.stamina <= 0.0f) {
                InvincibleMod.LOGGER.info(
                        "[InvincibleMod] Flight toggle rejected: stamina depleted"
                );
                return;
            }

            boolean newState = !previousState;

            abilities.flying = newState;

            player.onUpdateAbilities();

            InvincibleMod.LOGGER.info(
                    "[InvincibleMod] Flight toggle: {} -> {}, stamina={}, mayFly={}, onGround={}",
                    previousState ? "ON" : "OFF",
                    newState ? "ON" : "OFF",
                    data.stamina,
                    ((IPlayerExtension) player).mayFly(),
                    player.onGround()
            );
        });
    }
}
