
package com.sarous.invinciblemod;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DURABILITY_XP_PER_SOAK = BUILDER
            .comment("Durability XP required per 1.0 soak point. Higher = slower durability growth.")
            .defineInRange("durabilityXpPerSoak", 250.0, 1.0, 100000.0);

    public static final ModConfigSpec.DoubleValue DURABILITY_SOAK_CAP = BUILDER
            .comment("Maximum durability soak. -1 = no cap.")
            .defineInRange("durabilitySoakCap", -1.0, -1.0, 1000.0);

    public static final ModConfigSpec.DoubleValue STRENGTH_XP_PER_BONUS = BUILDER
            .comment("Strength XP required per 1.0 attack damage bonus. Higher = slower strength growth.")
            .defineInRange("strengthXpPerBonus", 500.0, 1.0, 1000000.0);

    // ===== Strength mining =====

    public static final ModConfigSpec.DoubleValue STRENGTH_MINING_BLOCK_MULTIPLIER = BUILDER
            .comment("Maximum Strength mining contribution relative to block destroy speed. Default: 10")
            .defineInRange("strengthMiningBlockMultiplier", 10.0, 0.0, 1000.0);

    // ===== Flight training =====

    public static final ModConfigSpec.DoubleValue FLIGHT_SOAK_DISTANCE_SCALE =
            BUILDER
                    .comment("Distance scaling factor for flight stamina soak. Lower = faster growth. Default: 15000")
                    .defineInRange(
                            "flightSoakDistanceScale",
                            15000.0,
                            1.0,
                            10000000.0
                    );

    public static final ModConfigSpec.DoubleValue FLIGHT_TRAINING_MIN_SPEED = BUILDER
            .comment("Minimum flight speed (blocks/second) required for distance-based flight training.")
            .defineInRange("flightTrainingMinSpeed", 1.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue FLIGHT_TRAINING_MAX_SPEED = BUILDER
            .comment("Reference maximum flight speed (blocks/second) used to normalize endurance training.")
            .defineInRange("flightTrainingMaxSpeed", 20.0, 0.1, 1000.0);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
