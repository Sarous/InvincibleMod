package com.sarous.invinciblemod;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;

public class InvinciblePlayerData {
    public double strengthXp = 0.0;
    public double durabilityXp = 0.0;
    public double regenProgress = 0.0;
    public double flightDistance = 0.0;
    public boolean flightUnlocked = false;

    public StrengthTier strengthTier = StrengthTier.FULL;
    public float strengthLimit = 0.0f;
    public boolean strengthUnlimited = true;
    public float flightLimit = 0.0f;
    public boolean flightUnlimited = true;

    public float stamina = 100.0f;
    public float lastHealth = 20.0f;

    /** Transient flag: was the last damage tick a deprivation source? */
    public boolean lastDamageWasDeprivation = false;

    public enum StrengthTier { VANILLA, RESTRAINED, FULL }

    public static final Codec<InvinciblePlayerData> CODEC =
        CompoundTag.CODEC.xmap(InvinciblePlayerData::fromNbt, InvinciblePlayerData::toNbt);

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("strength_xp", strengthXp);
        tag.putDouble("durability_xp", durabilityXp);
        tag.putDouble("regen_progress", regenProgress);
        tag.putDouble("flight_distance", flightDistance);
        tag.putBoolean("flight_unlocked", flightUnlocked);
        tag.putString("strength_tier", strengthTier.name());
        tag.putFloat("strength_limit", strengthLimit);
        tag.putBoolean("strength_unlimited", strengthUnlimited);
        tag.putFloat("flight_limit", flightLimit);
        tag.putBoolean("flight_unlimited", flightUnlimited);
        tag.putFloat("stamina", stamina);
        tag.putFloat("last_health", lastHealth);
        // lastDamageWasDeprivation is transient — not persisted.
        return tag;
    }

    public static InvinciblePlayerData fromNbt(CompoundTag tag) {
        InvinciblePlayerData data = new InvinciblePlayerData();
        data.strengthXp = tag.getDouble("strength_xp");
        data.durabilityXp = tag.getDouble("durability_xp");
        data.regenProgress = tag.getDouble("regen_progress");
        data.flightDistance = tag.getDouble("flight_distance");
        data.flightUnlocked = tag.getBoolean("flight_unlocked");
        try {
            data.strengthTier = StrengthTier.valueOf(tag.getString("strength_tier"));
        } catch (IllegalArgumentException ignored) {
            data.strengthTier = StrengthTier.FULL;
        }
        data.strengthLimit = tag.getFloat("strength_limit");
        data.strengthUnlimited = tag.getBoolean("strength_unlimited");
        data.flightLimit = tag.getFloat("flight_limit");
        data.flightUnlimited = tag.getBoolean("flight_unlimited");
        data.stamina = tag.getFloat("stamina");
        data.lastHealth = tag.getFloat("last_health");
        data.lastDamageWasDeprivation = false;
        return data;
    }
}