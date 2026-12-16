package com.sarous.mcinvincible;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(InvincibleMod.MODID)
public class InvincibleMod {
    public static final String MODID = "mc_invincible";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceLocation STRENGTH_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(MODID, "strength_bonus");

    /** Placeholder until curves are wired. Replace with a derived value later. */
    public static final double PLACEHOLDER_STRENGTH_BONUS = 1.0;

    public InvincibleMod(IEventBus modEventBus, ModContainer modContainer) {
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
    }
}