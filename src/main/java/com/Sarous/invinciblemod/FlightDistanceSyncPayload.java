
package com.sarous.invinciblemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FlightDistanceSyncPayload(double flightDistance)
        implements CustomPacketPayload {

    public static final Type<FlightDistanceSyncPayload> TYPE =
            new Type<>(
                    ResourceLocation.fromNamespaceAndPath(
                            InvincibleMod.MODID,
                            "flight_distance_sync"
                    )
            );

    public static final StreamCodec<ByteBuf, FlightDistanceSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE,
                    FlightDistanceSyncPayload::flightDistance,
                    FlightDistanceSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            FlightDistanceSyncPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            InvinciblePlayerData data =
                    context.player().getData(ModAttachments.PLAYER_DATA.get());

            data.flightDistance = payload.flightDistance();
        });
    }
}
