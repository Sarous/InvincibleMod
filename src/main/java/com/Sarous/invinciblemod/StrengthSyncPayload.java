package com.sarous.invinciblemod;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StrengthSyncPayload(double strengthXp)
        implements CustomPacketPayload {

    public static final Type<StrengthSyncPayload> TYPE =
            new Type<>(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                            InvincibleMod.MODID,
                            "strength_sync"
                    )
            );

    public static final StreamCodec<ByteBuf, StrengthSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE,
                    StrengthSyncPayload::strengthXp,
                    StrengthSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            StrengthSyncPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            InvinciblePlayerData data =
                    context.player().getData(ModAttachments.PLAYER_DATA.get());

            data.strengthXp = payload.strengthXp();
        });
    }
}
