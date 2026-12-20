package org.velddev.create_hydraulic_coupling.client;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.velddev.create_hydraulic_coupling.mixins.client.LevelRendererAccessor;

/**
 * Create draws a rotating part at {@code angle = offset + clock × speed × 0.3°} (clock in ticks). Changing the speed
 * therefore makes the part jump by {@code clock × Δspeed × 0.3°}, which looks like the part rolls back or twitches.
 * A ramp changes the speed every few ticks, so the twitch would be constant. This keeps the angle continuous by
 * moving the offset instead.
 */
public final class RotationClock {

    /** The clock used by whichever renderer is active: Flywheel's shader or Create's fallback renderer. */
    public static float ticks(Level level) {
        float partial = AnimationTickHolder.getPartialTicks(level);
        if (VisualizationManager.supportsVisualization(level))
            return ((LevelRendererAccessor) Minecraft.getInstance().levelRenderer).createHydraulicCoupling$getTicks() + partial;
        return AnimationTickHolder.getRenderTime(level);
    }

    /** New offset (degrees) that keeps the angle unchanged when the speed goes from {@code from} to {@code to}. */
    public static float compensate(float offset, float from, float to, Level level) {
        if (from == to || from == 0 || to == 0)
            return offset; // starting or stopping: keep Create's behaviour
        return (offset + (from - to) * ticks(level) * 0.3f) % 360f;
    }

    private RotationClock() {}
}
