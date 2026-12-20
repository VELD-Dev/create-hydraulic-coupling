package org.velddev.create_hydraulic_coupling;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.velddev.create_hydraulic_coupling.content.RampTimeBehaviour;

/**
 * Server config: one file per world (serverconfig/), controlled by the server and synced to players.
 * Only readable while a world is loaded: call get() at the point of use, never in a static initializer.
 */
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue COUPLER_MAX_TIME = BUILDER
            .comment("Longest ramp a hydraulic coupler may use, in ticks (20 = 1 second).",
                     "Longer settings are clamped without being changed, so raising this value restores them.",
                     "Lower it to limit network updates on servers with many or large networks. 0 makes every coupler instant.")
            .defineInRange("couplerMaxTime", RampTimeBehaviour.MAX_TICKS, 0, RampTimeBehaviour.MAX_TICKS);

    public static final ModConfigSpec.IntValue SPEED_UPDATE_INTERVAL = BUILDER
            .comment("Minimum number of ticks between two speed updates of a coupler's output while it ramps.",
                     "Every update changes the speed of the whole output network and is sent to nearby players,",
                     "so higher values are cheaper on large networks but make the ramp coarser.",
                     "The final speed is always applied at once.")
            .defineInRange("speedUpdateInterval", 2, 1, 20);

    static final ModConfigSpec SPEC = BUILDER.build();
}
