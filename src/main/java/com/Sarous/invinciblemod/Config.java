package com.sarous.invinciblemod;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DURABILITY_XP_PER_SOAK = BUILDER
            .comment("Durability XP required per 1.0 soak point. Higher = slower durability growth.")
            .defineInRange("durabilityXpPerSoak", 200.0, 1.0, 100000.0);

    public static final ModConfigSpec.DoubleValue DURABILITY_SOAK_CAP = BUILDER
            .comment("Maximum durability soak. -1 = no cap.")
            .defineInRange("durabilitySoakCap", -1.0, -1.0, 1000.0);

    public static final ModConfigSpec.DoubleValue STRENGTH_XP_PER_BONUS = BUILDER
            .comment("Strength XP required per 1.0 attack damage bonus. Higher = slower strength growth.")
            .defineInRange("strengthXpPerBonus", 5000.0, 1.0, 1000000.0);

    public static final ModConfigSpec SPEC = BUILDER.build();
}