
package com.sarous.invinciblemod;

import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = InvincibleMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class InvincibleEvents {

    private static final double TICKS_PER_SECOND = 20.0;

    private static final ResourceLocation FLIGHT_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "flight_unlock"
            );

    private static final Map<UUID, Double> LAST_FALL_DISTANCE = new HashMap<>();
    private static final Map<UUID, Boolean> WAS_FLYING_LAST_TICK = new HashMap<>();

    private static final Map<UUID, Integer> STAMINA_DIAGNOSTIC_TICKS =
            new HashMap<>();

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

    // ===== Strength synchronization =====

    private static void syncStrengthData(ServerPlayer player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        PacketDistributor.sendToPlayer(
                player,
                new StrengthSyncPayload(data.strengthXp)
        );
    }

    // ===== Flight progression synchronization =====

    private static void syncFlightDistance(ServerPlayer player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        PacketDistributor.sendToPlayer(
                player,
                new FlightDistanceSyncPayload(data.flightDistance)
        );
    }

    // ===== Durability: deprivation damage exclusion =====

    private static boolean isDeprivationDamage(
            net.minecraft.world.damagesource.DamageSource source) {

        return source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.IN_WALL);
    }

    // ===== Player tick =====

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        // ===== Durability XP =====

        float current = player.getHealth();
        float delta = data.lastHealth - current;

        if (delta > 0) {
            if (!data.lastDamageWasDeprivation) {
                data.durabilityXp += delta;
            }
        }

        data.lastHealth = current;

        // ===== Flight unlock =====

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

        // ===== Stamina, soak, and training =====

        var abilities = player.getAbilities();

        float staminaBefore = data.stamina;
        boolean wasFlying = abilities.flying;

        // Per-tick displacement.
        double movedThisTick = player.position().distanceTo(
                new net.minecraft.world.phys.Vec3(
                        player.xOld,
                        player.yOld,
                        player.zOld
                )
        );

        // Current speed in blocks/second.
        double speedBlocksPerSec = movedThisTick * TICKS_PER_SECOND;

        // Stamina soak from qualifying flight distance.
        double distance = Math.max(0.0, data.flightDistance);
        double scale = Config.FLIGHT_SOAK_DISTANCE_SCALE.get();

        double soak = (75.0 * distance) / (scale + distance);

        // Effective drain: (5 + speed) - soak, clamped at 0.
        float effectiveDrain = wasFlying
                ? (float) Math.max(
                        0.0,
                        (InvinciblePlayerData.BASE_FLIGHT_DRAIN_PER_SECOND
                                + speedBlocksPerSec) - soak
                )
                : 0.0f;

        data.staminaDrainPerSecond = effectiveDrain;

        // Regen; zero when starving.
        float staminaRegen = player.getFoodData().getFoodLevel() <= 0
                ? 0.0f
                : InvinciblePlayerData.STAMINA_REGEN_PER_SECOND;

        // Per-tick stamina change.
        float staminaChange =
                (staminaRegen - effectiveDrain) / (float) TICKS_PER_SECOND;

        data.stamina = Math.max(
                0.0f,
                Math.min(
                        InvinciblePlayerData.MAX_STAMINA,
                        data.stamina + staminaChange
                )
        );

        // Automatically disable flight when stamina is depleted.
        if (wasFlying && data.stamina <= 0.0f) {
            abilities.flying = false;
            data.staminaDrainPerSecond = 0.0f;

            player.onUpdateAbilities();

            InvincibleMod.LOGGER.info(
                    "[STAMINA] Flight disabled: stamina depleted for {}",
                    player.getName().getString()
            );
        }

        // Periodic diagnostic (once per second).
        int diagnosticTick = STAMINA_DIAGNOSTIC_TICKS.merge(
                player.getUUID(),
                1,
                Integer::sum
        );

        if (diagnosticTick >= 20) {
            STAMINA_DIAGNOSTIC_TICKS.put(player.getUUID(), 0);

            InvincibleMod.LOGGER.info(
                    "[STAMINA-REGEN] player={} flying={} before={} after={} change={} regen={} drain={} speed={} soak={} max={}",
                    player.getName().getString(),
                    wasFlying,
                    staminaBefore,
                    data.stamina,
                    staminaChange,
                    staminaRegen,
                    effectiveDrain,
                    speedBlocksPerSec,
                    soak,
                    InvinciblePlayerData.MAX_STAMINA
            );
        }

        // ===== Training: fractional distance + averaged endurance time =====

        if (wasFlying && data.stamina < staminaBefore) {

            // Maximum possible drain at the current biological flight speed maximum.
            double maxFlightDrain =
                    InvinciblePlayerData.BASE_FLIGHT_DRAIN_PER_SECOND
                            + data.getFlightVelocityMaximum();

            // Fractional valuation based on actual stamina expenditure.
            double trainingFraction = maxFlightDrain > 0.0
                    ? Math.min(1.0, effectiveDrain / maxFlightDrain)
                    : 0.0;

            // Flight time averages fractional expenditure with elapsed time.
            double timeIncrement = 1.0 / TICKS_PER_SECOND;

            data.flightTime +=
                    (trainingFraction + timeIncrement) / 2.0;

            // Flight distance uses fractional expenditure instead of raw displacement.
            if (speedBlocksPerSec >= Config.FLIGHT_TRAINING_MIN_SPEED.get()
                    && movedThisTick > 0.0) {

                data.flightDistance += trainingFraction;
                syncFlightDistance(player);
            }
        }

        // ===== Fall damage restoration =====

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

    // ===== Durability: derived soak =====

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
        syncStrengthData(player);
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

    // ===== Strength: punch mining =====

    private static double getStrengthBonus(Player player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double conversion = Config.STRENGTH_XP_PER_BONUS.get();

        if (conversion <= 0.0) return 0.0;

        return Math.max(0.0, data.strengthXp / conversion);
    }

    private static int getPunchMiningTier(Player player) {
        double punchDamage = 1.0 + getStrengthBonus(player);

        if (punchDamage >= 7.0) return 4;
        if (punchDamage >= 6.0) return 3;
        if (punchDamage >= 5.0) return 2;
        if (punchDamage >= 4.0) return 1;
        if (punchDamage >= 3.0) return 0;

        return -1;
    }

    private static int getRequiredMiningTier(BlockState state) {
        if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) return 3;
        if (state.is(BlockTags.NEEDS_IRON_TOOL)) return 2;
        if (state.is(BlockTags.NEEDS_STONE_TOOL)) return 1;

        if (state.requiresCorrectToolForDrops()) return 0;

        return -1;
    }

    @SubscribeEvent
    public static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        Player player = event.getEntity();

        if (!player.getMainHandItem().isEmpty()) return;
        if (player.isCreative() || player.isSpectator()) return;

        BlockState state = event.getTargetBlock();

        int requiredTier = getRequiredMiningTier(state);

        if (requiredTier < 0) return;

        int punchTier = getPunchMiningTier(player);

        if (punchTier >= requiredTier) {
            event.setCanHarvest(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();

        if (!player.getMainHandItem().isEmpty()) return;
        if (player.isCreative() || player.isSpectator()) return;

        double strengthBonus = getStrengthBonus(player);

        if (strengthBonus <= 0.0) return;

        BlockState state = event.getState();

        float destroySpeed = state.getDestroySpeed(
                player.level(),
                event.getPosition().orElse(BlockPos.ZERO)
        );

        if (destroySpeed < 0.0f) return;

        double relativeMultiplier =
                Config.STRENGTH_MINING_BLOCK_MULTIPLIER.get();

        double relativeCap = destroySpeed * relativeMultiplier;

        double appliedBonus = Math.min(
                strengthBonus,
                relativeCap
        );

        if (appliedBonus <= 0.0) return;

        float originalSpeed = event.getNewSpeed();

        event.setNewSpeed(
                (float) (originalSpeed + appliedBonus)
        );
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
        syncStrengthData(player);
        syncFlightDistance(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }

        InvincibleMod.LOGGER.info(
                "[InvincibleMod] Login: strengthXp={} durabilityXp={} flightUnlocked={} flightDistance={} flightTime={} mayFly={}",
                data.strengthXp,
                data.durabilityXp,
                data.flightUnlocked,
                data.flightDistance,
                data.flightTime,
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
        syncStrengthData(player);
        syncFlightDistance(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }
    }
}
