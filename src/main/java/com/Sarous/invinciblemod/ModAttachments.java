package com.sarous.invinciblemod;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, InvincibleMod.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<InvinciblePlayerData>> PLAYER_DATA =
        ATTACHMENT_TYPES.register("player_data",
            () -> AttachmentType.builder(InvinciblePlayerData::new)
                .serialize(InvinciblePlayerData.CODEC)
                .copyOnDeath()
                .build());
}
