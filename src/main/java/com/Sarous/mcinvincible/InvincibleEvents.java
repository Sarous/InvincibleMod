package com.sarous.mcinvincible;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = InvincibleMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class InvincibleEvents {

    // ===== Durability: net HP lost, tick-based =====

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        float current = player.getHealth();
        float delta = data.lastHealth - current;
        if (delta > 0) {
            data.durabilityXp += delta;
        }
        data.lastHealth = current;
    }

    // ===== Durability: flat soak on incoming damage =====

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        float incoming = event.getNewDamage();
        float soak = getDurabilitySoak(player);
        float penetrating = Math.max(0.0f, incoming - soak);

        InvincibleMod.LOGGER.info(
                "[MCInvincible] DamagePre: incoming={} soak={} penetrating={}",
                incoming, soak, penetrating);

        event.setNewDamage(penetrating);
    }

    private static float getDurabilitySoak(ServerPlayer player) {
        return (float) InvincibleMod.PLACEHOLDER_DURABILITY_SOAK;
    }

    // ===== Strength: mining =====

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (player.isCreative()) return;

        ItemStack tool = player.getMainHandItem();
        boolean validTool = tool.isEmpty()
                || tool.is(ItemTags.AXES)
                || tool.is(ItemTags.PICKAXES);
        if (!validTool) return;

        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        data.strengthXp += 1.0;
    }

    // ===== Strength: melee (non-lethal only) =====

    private static final Map<UUID, PreHitState> PRE_HIT = new HashMap<>();

    private static class PreHitState {
        double grossDamage;
        float targetHealthBefore;
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        if (target instanceof ArmorStand) return;
        if (player.isCreative()) return;

        PreHitState state = new PreHitState();
        state.grossDamage = event.getAmount();
        state.targetHealthBefore = target.getHealth();
        PRE_HIT.put(target.getUUID(), state);
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;

        PreHitState state = PRE_HIT.remove(event.getEntity().getUUID());
        if (state == null) return;

        if (event.getEntity().isDeadOrDying()) return;

        double xp = Math.min(state.grossDamage, state.targetHealthBefore);
        if (xp <= 0) return;

        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        data.strengthXp += xp;
    }

    // ===== Strength attribute application =====

    private static void applyStrengthAttribute(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attribute == null) return;
        attribute.removeModifier(InvincibleMod.STRENGTH_MODIFIER_ID);
        attribute.addPermanentModifier(new AttributeModifier(
                InvincibleMod.STRENGTH_MODIFIER_ID,
                InvincibleMod.PLACEHOLDER_STRENGTH_BONUS,
                AttributeModifier.Operation.ADD_VALUE));
    }

    // ===== Lifecycle =====

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        data.lastHealth = player.getHealth();
        applyStrengthAttribute(player);
        InvincibleMod.LOGGER.info("[MCInvincible] Login: strengthXp={} durabilityXp={} lastHealth={}",
                data.strengthXp, data.durabilityXp, data.lastHealth);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        data.lastHealth = player.getHealth();
        applyStrengthAttribute(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        InvinciblePlayerData data = player.getData(ModAttachments.PLAYER_DATA.get());
        InvincibleMod.LOGGER.info("[MCInvincible] Logout: strengthXp={} durabilityXp={}",
                data.strengthXp, data.durabilityXp);
    }
}