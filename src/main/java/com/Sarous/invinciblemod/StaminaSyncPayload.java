
package com.sarous.invinciblemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StaminaSyncPayload(float stamina)
        implements CustomPacketPayload {

    private static int receivedPacketCount = 0;

    public static final Type<StaminaSyncPayload> TYPE =
            new Type<>(
                    ResourceLocation.fromNamespaceAndPath(
                            InvincibleMod.MODID,
                            "stamina_sync"
                    )
            );

    public static final StreamCodec<ByteBuf, StaminaSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT,
                    StaminaSyncPayload::stamina,
                    StaminaSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            StaminaSyncPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            InvinciblePlayerData data =
                    context.player().getData(
                            ModAttachments.PLAYER_DATA.get()
                    );

            data.stamina = payload.stamina();

            receivedPacketCount++;

            if (receivedPacketCount == 1
                    || receivedPacketCount % 20 == 0) {
                InvincibleMod.LOGGER.info(
                        "[STAMINA-SYNC-CLIENT] received={} applied={} player={}",
                        receivedPacketCount,
                        data.stamina,
                        context.player().getName().getString()
                );
            }
        });
    }
}
