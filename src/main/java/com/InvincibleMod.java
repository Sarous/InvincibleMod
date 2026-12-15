package com.sarous.mcinvincible;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(InvincibleMod.MODID)
public class InvincibleMod {
    public static final String MODID = "mc_invincible";
    public static final Logger LOGGER = LogUtils.getLogger();

    public InvincibleMod(IEventBus modEventBus, ModContainer modContainer) {
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
    }
}