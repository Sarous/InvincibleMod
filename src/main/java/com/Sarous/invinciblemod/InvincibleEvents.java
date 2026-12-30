package com.sarous.invinciblemod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(
        modid = InvincibleMod.MODID,
        bus = EventBusSubscriber.Bus.GAME
)
public class InvincibleEvents {

    private static final double TICKS_PER_SECOND = 20.0;
    private static final double FLIGHT_DISTANCE_TOLERANCE = 1.10;
    private static final ResourceLocation FLIGHT_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(
                    InvincibleMod.MODID,
                    "flight_unlock"
            );

    private static final Map<UUID, Double> LAST_FALL_DISTANCE =
            new HashMap<>();
    private static final Map<UUID, Boolean> WAS_FLYING_LAST_TICK =
            new HashMap<>();
    /*
     * Previous server-observed position used for flight-distance tracking.
     */
    private static final Map<UUID, Vec3> LAST_FLIGHT_POSITION =
            new HashMap<>();

    private static final Map<UUID, Double> AIR_DEBT = new HashMap<>();

    private static final Map<UUID, PreHitState> PRE_HIT = new HashMap<>();
    private static final long PRE_HIT_MAX_AGE_TICKS = 20L;

        private static class PreHitState {
        double grossDamage;
        float targetHealthBefore;
        long createdAtTick;
        }

    // ===== Flight distance measurement =====

    private static double getQualifyingFlightDistance(
            ServerPlayer player,
            InvinciblePlayerData data
    ) {
        UUID playerId = player.getUUID();

        Vec3 currentPosition = player.position();

        Vec3 previousPosition = LAST_FLIGHT_POSITION.put(
                playerId,
                currentPosition
        );
        if (previousPosition == null) {
            return 0.0;
        }

        double observedDistance =
                currentPosition.distanceTo(previousPosition);

        double maximumPerTick =
                data.getFlightVelocityMaximum() / TICKS_PER_SECOND;

        double permittedDistance =
                maximumPerTick * FLIGHT_DISTANCE_TOLERANCE;

        return Math.min(
                observedDistance,
                permittedDistance
        );
    }
    // ===== Flight permission =====

    private static void applyFlightPermission(ServerPlayer player) {
        AttributeInstance attribute =
                player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);

        if (attribute == null) {
            return;
        }
        if (!attribute.hasModifier(FLIGHT_MODIFIER_ID)) {
            attribute.addPermanentModifier(new AttributeModifier(
                    FLIGHT_MODIFIER_ID,
                    1.0,
                    AttributeModifier.Operation.ADD_VALUE
            ));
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

    private static boolean isDeprivationDamage(DamageSource source) {
        return source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.IN_WALL);
    }

    // ===== Player tick =====

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID playerId = player.getUUID();

        if (player.isCreative() || player.isSpectator()) {
            LAST_FLIGHT_POSITION.remove(playerId);
            return;
        }

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        // ===== Durability XP =====

        float currentHealth = player.getHealth();
        float healthLost = data.lastHealth - currentHealth;
        if (healthLost > 0.0f && !data.lastDamageWasDeprivation) {
            data.durabilityXp += healthLost;
        }

        data.lastHealth = currentHealth;

        // ===== Flight unlock =====

        if (!data.flightUnlocked
                && (data.strengthXp > 0.0 || data.durabilityXp > 0.0)) {
            data.flightUnlocked = true;
        }

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }

        // ===== Stamina, soak, and flight training =====
        var abilities = player.getAbilities();
        boolean wasFlying = abilities.flying;

        double qualifyingDistance = 0.0;

        if (wasFlying) {
            qualifyingDistance =
                    getQualifyingFlightDistance(player, data);
        } else {
            LAST_FLIGHT_POSITION.remove(playerId);
        }

        double inputSpeedBlocksPerSecond =
                qualifyingDistance * TICKS_PER_SECOND;
        // Stamina soak is derived from qualifying flight time.
        double qualifyingFlightTime = Math.max(0.0, data.flightTime);
        double soakDistanceScale =
                Config.FLIGHT_SOAK_DISTANCE_SCALE.get();

        double staminaSoak =
                (80.0 * qualifyingFlightTime)
                        / (soakDistanceScale + qualifyingFlightTime);
        /*
         * Calculate drain before soak. This value drives flight training
         * even when stamina soak reduces the actual stamina cost to zero.
         */
        float preSoakDrainPerSecond = wasFlying
                ? (float) (
                        InvinciblePlayerData.BASE_FLIGHT_DRAIN_PER_SECOND
                                + inputSpeedBlocksPerSecond
                )
                : 0.0f;
        float effectiveDrainPerSecond = wasFlying
                ? (float) Math.max(
                        0.0,
                        preSoakDrainPerSecond - staminaSoak
                )
                : 0.0f;

        data.staminaDrainPerSecond = effectiveDrainPerSecond;

        float staminaRegenerationPerSecond =
                player.getFoodData().getFoodLevel() <= 0
                        ? 0.0f
                        : InvinciblePlayerData.STAMINA_REGEN_PER_SECOND;
        float staminaChangePerTick =
                (staminaRegenerationPerSecond - effectiveDrainPerSecond)
                        / (float) TICKS_PER_SECOND;

        data.stamina = Math.max(
                0.0f,
                Math.min(
                        InvinciblePlayerData.MAX_STAMINA,
                        data.stamina + staminaChangePerTick
                )
        );

        // ===== Automatic flight shutdown =====
        if (wasFlying && data.stamina <= 0.0f) {
            abilities.flying = false;
            data.staminaDrainPerSecond = 0.0f;
            player.onUpdateAbilities();
        }

        // ===== Flight training =====

        if (wasFlying) {
            double currentMaximumFlightSpeed =
                    data.getFlightVelocityMaximum();
            double speedTrainingFraction =
                    currentMaximumFlightSpeed > 0.0
                            ? inputSpeedBlocksPerSecond
                                    / currentMaximumFlightSpeed
                            : 0.0;

        // Speed XP: require 25% of maximum speed, then apply compensation.
        double speedSoak = currentMaximumFlightSpeed / 4.0;
        double speedExperience = Math.max(
                0.0,
                inputSpeedBlocksPerSecond - speedSoak
        ) * 1.4 / TICKS_PER_SECOND;

        // Record speed experience.
        if (speedExperience > 0.0) {
                data.flightDistance += speedExperience;
                syncFlightDistance(player);
        }

        // Stamina XP: average speed experience with baseline flight time.
                double staminaExperience =
                (speedExperience * TICKS_PER_SECOND + 1.0)
                / (2.0 * TICKS_PER_SECOND);

        data.flightTime += staminaExperience;
        }

        // ===== Fall damage restoration =====
        if (data.flightUnlocked) {
            boolean currentlyFlying = abilities.flying;
            double currentFallDistance = player.fallDistance;
            boolean onGround = player.onGround();

            Double previousFallDistance =
                    LAST_FALL_DISTANCE.get(playerId);
            Boolean previouslyFlying =
                    WAS_FLYING_LAST_TICK.get(playerId);
            if (previousFallDistance != null
                    && previousFallDistance > 3.0
                    && onGround
                    && !Boolean.TRUE.equals(previouslyFlying)
                    && player.level().getGameRules().getBoolean(
                            GameRules.RULE_FALL_DAMAGE
                    )) {
                float restoredFallDamage =
                        (float) (previousFallDistance - 3.0);
                if (restoredFallDamage > 0.0f) {
                    player.hurt(
                            player.damageSources().fall(),
                            restoredFallDamage
                    );
                }
            }
            LAST_FALL_DISTANCE.put(
                    playerId,
                    onGround ? 0.0 : currentFallDistance
            );
            WAS_FLYING_LAST_TICK.put(
                    playerId,
                    currentlyFlying
            );
        }
    }

    // ===== Durability: derived soak =====
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.lastDamageWasDeprivation =
                isDeprivationDamage(event.getSource());

        if (data.lastDamageWasDeprivation) {
            return;
        }

        float incomingDamage = event.getNewDamage();
        float durabilitySoak = getDurabilitySoak(player);
        float penetratingDamage =
                Math.max(0.0f, incomingDamage - durabilitySoak);
        event.setNewDamage(penetratingDamage);
    }

    private static float getDurabilitySoak(ServerPlayer player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double soak =
                data.durabilityXp / Config.DURABILITY_XP_PER_SOAK.get();

        double soakCap = Config.DURABILITY_SOAK_CAP.get();

        if (soakCap >= 0.0) {
            soak = Math.min(soak, soakCap);
        }

        return (float) soak;
    }
    // ===== Durability: air drain reduction =====

    @SubscribeEvent
    public static void onLivingBreathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        if (event.canBreathe()) {
            return;
        }

        // Reuse the existing durability soak for air consumption reduction.
        double damageSoak = getDurabilitySoak(player);

        double airConsumptionRate =
                1.0 / (1.0 + damageSoak);

        double accumulatedAirDebt =
                AIR_DEBT.getOrDefault(player.getUUID(), 0.0)
                        + airConsumptionRate;

        int airToConsume = (int) accumulatedAirDebt;

        AIR_DEBT.put(
                player.getUUID(),
                accumulatedAirDebt - airToConsume
        );
        event.setConsumeAirAmount(airToConsume);
    }

    // ===== Strength: melee (non-lethal only) =====

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }

        if (!(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (target instanceof ArmorStand || player.isCreative()) {
            return;
        }

        PreHitState hitState = new PreHitState();
        hitState.grossDamage = event.getAmount();
        hitState.targetHealthBefore = target.getHealth();

        hitState.createdAtTick =
                player.serverLevel().getServer().overworld().getGameTime();

        PRE_HIT.put(target.getUUID(), hitState);
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }

        PreHitState hitState =
                PRE_HIT.remove(event.getEntity().getUUID());

        if (hitState == null || event.getEntity().isDeadOrDying()) {
            return;
        }

        double strengthExperience = Math.min(
                hitState.grossDamage,
                hitState.targetHealthBefore
        );

        if (strengthExperience <= 0.0) {
            return;
        }
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.strengthXp += strengthExperience;
        applyStrengthAttribute(player);
        syncStrengthData(player);
    }

        // ===== Strength: mining experience =====

        private static int getBlockMiningTier(BlockState blockState) {

        if (blockState.is(BlockTags.NEEDS_DIAMOND_TOOL)) return 4;
        if (blockState.is(BlockTags.NEEDS_IRON_TOOL)) return 3;
        if (blockState.is(BlockTags.NEEDS_STONE_TOOL)) return 2;
        if (blockState.requiresCorrectToolForDrops()) return 1;
        return 0;
        }

        private static int getPickaxeMiningTier(ItemStack item) {
        if (item.is(Items.NETHERITE_PICKAXE)) return 5;
        if (item.is(Items.DIAMOND_PICKAXE)) return 4;
        if (item.is(Items.IRON_PICKAXE)) return 3;
        if (item.is(Items.STONE_PICKAXE)) return 2;
        if (item.is(Items.WOODEN_PICKAXE) || item.is(Items.GOLDEN_PICKAXE)) return 1;
        return 0;
        }
        public static void refreshStrength(ServerPlayer player) {
        applyStrengthAttribute(player);
        syncStrengthData(player);
        }

        @SubscribeEvent
        public static void onBlockBreak(BlockDropsEvent event) {

        if (!(event.getBreaker() instanceof ServerPlayer player)) {
                return;
        }

        if (player.isCreative() || player.isSpectator()) {
                return;
        }

        refreshStrength(player);

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double attackBonus = player.getAttribute(Attributes.ATTACK_DAMAGE)
                .getModifier(InvincibleMod.STRENGTH_MODIFIER_ID) != null
                ? player.getAttribute(Attributes.ATTACK_DAMAGE)
                        .getModifier(InvincibleMod.STRENGTH_MODIFIER_ID)
                        .amount()
                : 0.0;

        boolean withPickaxe = player.getMainHandItem().is(ItemTags.PICKAXES);
        boolean unarmed = player.getMainHandItem().isEmpty();

        double xpAward = 0.0;

        if (unarmed) {

        double strengthTier = Math.max(0.0, attackBonus);
        double blockTier = getBlockMiningTier(event.getState());

        xpAward = Math.max(0.0, blockTier + 3.0 - strengthTier);

        System.out.println("[MINING XP, Unarmed] BlockTier=" + blockTier
                + " | AttackBonus=" + attackBonus
                + " | XPAward=" + xpAward);
        }

        if (withPickaxe) {

                double pickaxeTier = getPickaxeMiningTier(player.getMainHandItem());
                double strengthTier = Math.max(0.0, attackBonus);
                double blockTier = getBlockMiningTier(event.getState());

                double remainingTier = Math.max(0.0, blockTier - pickaxeTier);
                xpAward = Math.max(0.0, remainingTier + 2.0 - strengthTier);

                System.out.println("[MINING XP, withPickaxe] BlockTier=" + blockTier
                        + " | PickaxeTier=" + pickaxeTier
                        + " | AttackBonus=" + attackBonus
                        + " | XPAward=" + xpAward);
        }

        if (unarmed || withPickaxe) {
                data.strengthXp += xpAward;
        }
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
                long currentTick =
                        event.getServer().overworld().getGameTime();

                PRE_HIT.entrySet().removeIf(entry ->
                        currentTick - entry.getValue().createdAtTick
                                >= PRE_HIT_MAX_AGE_TICKS
                );
        }

    // ===== Strength: derived bonus, applied to attribute =====

    public static void applyStrengthAttribute(ServerPlayer player) {
        var attackDamageAttribute =
                player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamageAttribute == null) {
            return;
        }

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        double strengthBonus =
                data.strengthXp / Config.STRENGTH_XP_PER_BONUS.get();

        attackDamageAttribute.removeModifier(
                InvincibleMod.STRENGTH_MODIFIER_ID
        );
        attackDamageAttribute.addPermanentModifier(
                new AttributeModifier(
                        InvincibleMod.STRENGTH_MODIFIER_ID,
                        strengthBonus,
                        AttributeModifier.Operation.ADD_VALUE
                )
        );
    }

    // ===== Strength: punch mining =====

    private static double getStrengthBonus(Player player) {
        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());
        double experiencePerBonus =
                Config.STRENGTH_XP_PER_BONUS.get();

        if (experiencePerBonus <= 0.0) {
            return 0.0;
        }

        return Math.max(
                0.0,
                data.strengthXp / experiencePerBonus
        );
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
    private static int getRequiredMiningTier(BlockState blockState) {
        if (blockState.is(BlockTags.NEEDS_DIAMOND_TOOL)) return 3;
        if (blockState.is(BlockTags.NEEDS_IRON_TOOL)) return 2;
        if (blockState.is(BlockTags.NEEDS_STONE_TOOL)) return 1;
        if (blockState.requiresCorrectToolForDrops()) return 0;

        return -1;
    }

    @SubscribeEvent
    public static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        Player player = event.getEntity();
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        BlockState targetBlockState = event.getTargetBlock();
        int requiredMiningTier =
                getRequiredMiningTier(targetBlockState);

        if (requiredMiningTier < 0) {
            return;
        }

        int playerPunchTier = getPunchMiningTier(player);

        if (playerPunchTier >= requiredMiningTier) {
            event.setCanHarvest(true);
        }
    }
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();

        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        double strengthBonus = getStrengthBonus(player);

        if (strengthBonus <= 0.0) {
            return;
        }
        BlockState blockState = event.getState();
        float blockDestroySpeed = blockState.getDestroySpeed(
                player.level(),
                event.getPosition().orElse(BlockPos.ZERO)
        );

        if (blockDestroySpeed < 0.0f) {
            return;
        }

        double relativeBlockMultiplier =
                Config.STRENGTH_MINING_BLOCK_MULTIPLIER.get();

        double relativeStrengthCap =
                blockDestroySpeed * relativeBlockMultiplier;
        double appliedStrengthBonus =
                Math.min(strengthBonus, relativeStrengthCap);

        if (appliedStrengthBonus <= 0.0) {
            return;
        }

        float originalBreakSpeed = event.getNewSpeed();

        event.setNewSpeed(
                (float) (originalBreakSpeed + appliedStrengthBonus)
        );
    }

    // ===== Lifecycle =====
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());

        data.lastHealth = player.getHealth();
        data.lastDamageWasDeprivation = false;

        clearTransientPlayerState(player);
        applyStrengthAttribute(player);
        syncStrengthData(player);
        syncFlightDistance(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        InvinciblePlayerData data =
                player.getData(ModAttachments.PLAYER_DATA.get());
        clearTransientPlayerState(player);

        applyStrengthAttribute(player);
        syncStrengthData(player);
        syncFlightDistance(player);

        if (data.flightUnlocked) {
            applyFlightPermission(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        clearTransientPlayerState(player);
    }
        @SubscribeEvent
        public static void onDimensionChange(
                PlayerEvent.PlayerChangedDimensionEvent event
        ) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
                return;
        }

        LAST_FLIGHT_POSITION.remove(player.getUUID());

        // Synchronize the authoritative flight distance after dimension travel.
        syncFlightDistance(player);
        }
    private static void clearTransientPlayerState(ServerPlayer player) {
        UUID playerId = player.getUUID();
        AIR_DEBT.remove(playerId);
        LAST_FALL_DISTANCE.remove(playerId);
        WAS_FLYING_LAST_TICK.remove(playerId);
        LAST_FLIGHT_POSITION.remove(playerId);
    }
        /**
         * Compatibility handler for the existing flight-input payload.
         * Flight progression now uses server-observed movement instead.
         */
        static void recordFlightInputMovement(
                ServerPlayer player,
                double x,
                double y,
                double z
        ) {
        // Intentionally unused.
        }
}