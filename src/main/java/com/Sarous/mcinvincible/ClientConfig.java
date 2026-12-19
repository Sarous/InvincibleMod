package com.sarous.mcinvincible;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue WALK_CAP = BUILDER
            .comment(
                    "Walking-flight speed cap, in blocks per second. Applies to all three axes "
                            + "(forward, strafe, vertical) when the sprint key is not held. "
                            + "Sprinting uses full creative flight speed. "
                            + "Default is vanilla player ground walking speed (4.317 blocks/second).")
            .defineInRange("walkCap", 4.317, 0.1, 100.0);

    public static final ModConfigSpec SPEC = BUILDER.build();
}