package com.sarous.invinciblemod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = InvincibleMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class InvincibleEvents {

    private static final ResourceLocation FLIGHT_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "flight_unlock"
            );

    // Fall damage restoration: mayfly suppresses vanilla fall damage,
    // so we track fall distance manually and re-apply on landing
    // when the player was not flying.
    private static final Map<UUID, Double> LAST_FALL_DISTANCE = new HashMap<>();
    private static final Map<UUID, Boolean> WAS_FLYING_LAST_TICK = new HashMap<>();

    // ===== Flight permission =====

    private static void applyFlightPermission(ServerPlayer player) {
        AttributeInstance attribute =
                player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);

        if (attribute == null) {
            InvincibleMod.LOGGER.error(
                    "[InvincibleMod] CREATIVE_FLIGHT attribute unavailable for {}",
                    player.getName().getString()
            );
            return;
        }

        if (!attribute.hasModifier(FLIGHT_MODIFIER_ID)) {
            attribute.addPermanentModifier(new AttributeModifier(
                    FLIGHT_MODIFIER_ID,
                    1.0,
                    AttributeModifier.Operation.ADD_VALUE
            ));

            InvincibleMod.LOGGER.info(
                    "[InvincibleMod] Creative flight permission granted to {}",
                    player.getName().getString()
            );
        }
    }

    // ===== Durability: deprivation damage exclusion =====

    private static boolean isDeprivationDamage(
            net.minecraft.world.damagesource.DamageSource source) {

        return source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.IN_WALL);
    }

    // ===== Durability: net HP lost, tick-based =====

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        float current = player.getHealth();
        float delta = data.lastHealth - current;

        if (delta > 0) {
            if (!data.lastDamageWasDeprivation) {
                data.durabilityXp += delta;
            }
        }

        data.lastHealth = current;

        // Flight unlock
        if (!data.flightUnlocked
                && (data.strengthXp > 0 || data.durabilityXp > 0)) {

            data.flightUnlocked = true;

            InvincibleMod.LOGGER.info(
                    "[InvincibleMod] Flight unlocked"
            );
        }

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }

        // Flight distance tracking
        var abilities = player.getAbilities();

        if (abilities.flying) {
            double moved = player.position().distanceTo(
                    new net.minecraft.world.phys.Vec3(
                            player.xOld,
                            player.yOld,
                            player.zOld
                    )
            );

            if (moved > 0) {
                data.flightDistance += moved;
            }
        }

        // Fall damage restoration (mayfly suppresses vanilla fall damage)
        if (data.flightUnlocked) {
            boolean flying = abilities.flying;
            double fall = player.fallDistance;
            boolean onGround = player.onGround();

            Double prevFall = LAST_FALL_DISTANCE.get(player.getUUID());
            Boolean prevFlying = WAS_FLYING_LAST_TICK.get(player.getUUID());

            if (prevFall != null && prevFall > 3.0 && onGround
                    && !Boolean.TRUE.equals(prevFlying)
                    && player.level().getGameRules().getBoolean(GameRules.RULE_FALL_DAMAGE)) {
                float damage = (float) (prevFall - 3.0);
                if (damage > 0.0f) {
                    player.hurt(player.damageSources().fall(), damage);
                }
            }

            LAST_FALL_DISTANCE.put(player.getUUID(), onGround ? 0.0 : fall);
            WAS_FLYING_LAST_TICK.put(player.getUUID(), flying);
        }
    }

    // ===== Durability: derived soak (non-deprivation only) =====

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.lastDamageWasDeprivation =
                isDeprivationDamage(event.getSource());

        if (data.lastDamageWasDeprivation) return;

        float incoming = event.getNewDamage();
        float soak = getDurabilitySoak(player);
        float penetrating = Math.max(0.0f, incoming - soak);

        event.setNewDamage(penetrating);
    }

    private static float getDurabilitySoak(ServerPlayer player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double soak =
                data.durabilityXp / Config.DURABILITY_XP_PER_SOAK.get();

        double cap = Config.DURABILITY_SOAK_CAP.get();

        if (cap >= 0.0) {
            soak = Math.min(soak, cap);
        }

        return (float) soak;
    }

    // ===== Durability: air drain reduction =====

    private static final double AIR_BONUS_MAX = 79.0;
    private static final double AIR_BONUS_K = 200.0;

    private static final Map<UUID, Double> AIR_DEBT = new HashMap<>();

    @SubscribeEvent
    public static void onLivingBreathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (event.canBreathe()) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double bonus = AIR_BONUS_MAX
                * (1.0 - Math.exp(-data.durabilityXp / AIR_BONUS_K));

        double rate = 1.0 / (1.0 + bonus);

        double debt = AIR_DEBT.getOrDefault(player.getUUID(), 0.0) + rate;

        int consume = (int) debt;

        AIR_DEBT.put(player.getUUID(), debt - consume);

        event.setConsumeAirAmount(consume);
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

        double xp = Math.min(
                state.grossDamage,
                state.targetHealthBefore
        );

        if (xp <= 0) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.strengthXp += xp;

        applyStrengthAttribute(player);
    }

    // ===== Strength: derived bonus, applied to attribute =====

    private static void applyStrengthAttribute(ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);

        if (attribute == null) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double bonus =
                data.strengthXp / Config.STRENGTH_XP_PER_BONUS.get();

        attribute.removeModifier(InvincibleMod.STRENGTH_MODIFIER_ID);

        attribute.addPermanentModifier(new AttributeModifier(
                InvincibleMod.STRENGTH_MODIFIER_ID,
                bonus,
                AttributeModifier.Operation.ADD_VALUE
        ));
    }

    // ===== Strength: punch-mining harvest override =====

    @SubscribeEvent
    public static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        Player player = event.getEntity();

        if (!player.getMainHandItem().isEmpty()) return;

        double bonus = getStrengthBonus(player);

        int effectiveLevel = (int) Math.floor(1.0 + bonus) - 2;

        if (effectiveLevel < 0) return;

        BlockState state = event.getTargetBlock();

        int requiredLevel = 0;

        if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
            requiredLevel = 3;
        } else if (state.is(BlockTags.NEEDS_IRON_TOOL)) {
            requiredLevel = 2;
        } else if (state.is(BlockTags.NEEDS_STONE_TOOL)) {
            requiredLevel = 1;
        }

        if (effectiveLevel >= requiredLevel) {
            event.setCanHarvest(true);
        }
    }

    private static double getStrengthBonus(Player player) {
        if (!(player instanceof ServerPlayer sp)) {
            var attr = player.getAttribute(Attributes.ATTACK_DAMAGE);

            if (attr == null) return 0.0;

            return attr.getValue() - 1.0;
        }

        InvinciblePlayerData data =
                sp.getData(ModAttachments.PLAYER_DATA.get());

        return data.strengthXp / Config.STRENGTH_XP_PER_BONUS.get();
    }

    // ===== Lifecycle =====

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.lastHealth = player.getHealth();
        data.lastDamageWasDeprivation = false;

        AIR_DEBT.remove(player.getUUID());

        applyStrengthAttribute(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] Login: strengthXp={} durabilityXp={} flightUnlocked={} flightDistance={} mayFly={}",
                data.strengthXp,
                data.durabilityXp,
                data.flightUnlocked,
                data.flightDistance,
                ((IPlayerExtension) player).mayFly()
        );
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.lastHealth = player.getHealth();
        data.lastDamageWasDeprivation = false;

        AIR_DEBT.remove(player.getUUID());

        LAST_FALL_DISTANCE.remove(player.getUUID());
        WAS_FLYING_LAST_TICK.remove(player.getUUID());

        applyStrengthAttribute(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        AIR_DEBT.remove(player.getUUID());
        LAST_FALL_DISTANCE.remove(player.getUUID());
        WAS_FLYING_LAST_TICK.remove(player.getUUID());

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] Logout: strengthXp={} durabilityXp={} flightDistance={}",
                data.strengthXp,
                data.durabilityXp,
                data.flightDistance
        );
    }
}