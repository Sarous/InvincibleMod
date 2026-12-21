
package com.sarous.invinciblemod;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {

    private static final ModConfigSpec.Builder BUILDER =
            new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue WALK_CAP =
            BUILDER
                    .comment("Low-speed flight cap, in blocks per second. Applies independently to mouseward/anti-mouseward movement, left/right strafing, and world-vertical movement when sprint flight is not toggled. Does not override your Flight Speed skill hard cap. Set to -1 to disable the cap. Default: 4.317 (vanilla walking speed). Allowed values: -1 or 0.1 to 100.0.")
                    .defineInRange("walkCap", 4.317, -1.0, 100.0);

    public static final ModConfigSpec.DoubleValue SPRINT_CAP =
            BUILDER
                    .comment("High-speed flight cap, in blocks per second. Applies independently to mouseward/anti-mouseward movement, left/right strafing, and world-vertical movement when sprint flight is toggled. Does not override your Flight Speed skill hard cap. Set to -1 to disable the cap. Default: 100. Allowed values: -1 or 0.1 to 100.0.")
                    .defineInRange("sprintCap", 100.0, -1.0, 100.0);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
