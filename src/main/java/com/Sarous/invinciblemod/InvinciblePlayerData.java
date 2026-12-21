package com.sarous.invinciblemod;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;

public class InvinciblePlayerData {
    public double strengthXp = 0.0;
    public double durabilityXp = 0.0;
    public double regenProgress = 0.0;

    // Distance flown while stamina is actually decreasing.
    public double flightDistance = 0.0;

    public boolean flightUnlocked = false;

    public StrengthTier strengthTier = StrengthTier.FULL;
    public float strengthLimit = 0.0f;
    public boolean strengthUnlimited = true;
    public float flightLimit = 0.0f;
    public boolean flightUnlimited = true;

    // ===== Stamina =====

    public static final float MAX_STAMINA = 100.0f;

    // Constant regeneration, including while flying.
    public static final float STAMINA_REGEN_PER_SECOND = 1.0f;

    // Baseline flight drain, before any per-block modifier.
    public static final float BASE_FLIGHT_DRAIN_PER_SECOND = 5.0f;

    public float stamina = MAX_STAMINA;

    // Current total flight drain, including future modifiers.
    // Not persisted.
    public float staminaDrainPerSecond = 0.0f;

    public float lastHealth = 20.0f;

    /** Transient flag: was the last damage tick a deprivation source? */
    public boolean lastDamageWasDeprivation = false;

    public enum StrengthTier {
        VANILLA,
        RESTRAINED,
        FULL
    }

    public static final Codec<InvinciblePlayerData> CODEC =
            CompoundTag.CODEC.xmap(
                    InvinciblePlayerData::fromNbt,
                    InvinciblePlayerData::toNbt
            );

    /**
     * Calculates maximum flight velocity from qualifying flight distance.
     */
    public double getFlightVelocityMaximum() {
        double distance = Math.max(0.0, flightDistance);

        return (100.0 * distance) / (20000.0 + distance) + 1.0;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();

        tag.putDouble("strength_xp", strengthXp);
        tag.putDouble("durability_xp", durabilityXp);
        tag.putDouble("regen_progress", regenProgress);

        // New key: only qualifying flight distance is stored here.
        tag.putDouble("qualifying_flight_distance", flightDistance);

        tag.putBoolean("flight_unlocked", flightUnlocked);
        tag.putString("strength_tier", strengthTier.name());

        tag.putFloat("strength_limit", strengthLimit);
        tag.putBoolean("strength_unlimited", strengthUnlimited);

        tag.putFloat("flight_limit", flightLimit);
        tag.putBoolean("flight_unlimited", flightUnlimited);

        tag.putFloat("stamina", stamina);
        tag.putFloat("last_health", lastHealth);

        // staminaDrainPerSecond and lastDamageWasDeprivation are transient.
        return tag;
    }

    public static InvinciblePlayerData fromNbt(CompoundTag tag) {
        InvinciblePlayerData data = new InvinciblePlayerData();

        data.strengthXp = tag.getDouble("strength_xp");
        data.durabilityXp = tag.getDouble("durability_xp");
        data.regenProgress = tag.getDouble("regen_progress");

        // Old "flight_distance" data is intentionally not imported.
        // This prevents previously accumulated unqualified distance
        // from counting toward the new flight progression.
        data.flightDistance = tag.getDouble("qualifying_flight_distance");

        data.flightUnlocked = tag.getBoolean("flight_unlocked");

        try {
            data.strengthTier = StrengthTier.valueOf(
                    tag.getString("strength_tier")
            );
        } catch (IllegalArgumentException ignored) {
            data.strengthTier = StrengthTier.FULL;
        }

        data.strengthLimit = tag.getFloat("strength_limit");
        data.strengthUnlimited = tag.getBoolean("strength_unlimited");

        data.flightLimit = tag.getFloat("flight_limit");
        data.flightUnlimited = tag.getBoolean("flight_unlimited");

        data.stamina = Math.max(
                0.0f,
                Math.min(
                        MAX_STAMINA,
                        tag.contains("stamina")
                                ? tag.getFloat("stamina")
                                : MAX_STAMINA
                )
        );

        data.lastHealth = tag.getFloat("last_health");

        // Transient values reset when the data is loaded.
        data.staminaDrainPerSecond = 0.0f;
        data.lastDamageWasDeprivation = false;

        return data;
    }
}