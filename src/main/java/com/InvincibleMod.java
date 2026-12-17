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

    /** Durability XP required per 1.0 soak point. Higher = slower durability growth. */
    public static final double DURABILITY_XP_PER_SOAK = 200.0;

    /** Strength XP required per 1.0 attack damage bonus. Higher = slower strength growth. */
    public static final double STRENGTH_XP_PER_BONUS = 5000.0;

    public InvincibleMod(IEventBus modEventBus, ModContainer modContainer) {
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
    }
}