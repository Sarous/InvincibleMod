package com.sarous.mcinvincible;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FlightTogglePayload() implements CustomPacketPayload {

    public static final Type<FlightTogglePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID, "flight_toggle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlightTogglePayload> STREAM_CODEC =
            StreamCodec.unit(new FlightTogglePayload());

    @Override
    public Type<FlightTogglePayload> type() {
        return TYPE;
    }

    public static void handle(FlightTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
            if (!data.flightUnlocked) return;

            var abilities = player.getAbilities();
            if (abilities.flying) {
                abilities.flying = false;
                abilities.mayfly = false;
                InvincibleMod.LOGGER.info("[MCInvincible] FlightToggle: turning OFF");
            } else {
                abilities.mayfly = true;
                abilities.flying = true;
                InvincibleMod.LOGGER.info("[MCInvincible] FlightToggle: turning ON");
            }
            player.onUpdateAbilities();
        });
    }
}