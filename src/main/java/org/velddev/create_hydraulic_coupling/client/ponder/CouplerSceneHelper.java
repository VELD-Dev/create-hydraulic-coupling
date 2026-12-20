package org.velddev.create_hydraulic_coupling.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;

/**
 * Shortcuts for the coupler's Ponder scenes. Ponder simulates nothing: every speed shown is set by the script,
 * and the coupler's two rotors read two different values (see {@link #setInput} and {@link #setOutput}).
 */
public class CouplerSceneHelper {

    /** Easing curves for {@link #ramp}: map progress 0..1 to speed fraction 0..1. */
    public static final DoubleUnaryOperator LINEAR = t -> t;
    public static final DoubleUnaryOperator EASE_IN = t -> t * t;
    public static final DoubleUnaryOperator EASE_OUT = t -> 1 - (1 - t) * (1 - t);
    public static final DoubleUnaryOperator EASE_IN_OUT = t -> t * t * (3 - 2 * t);

    private final CreateSceneBuilder scene;
    private final SceneBuildingUtil util;
    private final BlockPos coupler;
    private final Selection inputSide;
    private final Selection outputSide;

    /**
     * @param coupler    position of the coupler in the schematic
     * @param inputSide  the blocks driving the coupler (motor, input shafts), without the coupler
     * @param outputSide the blocks driven by the coupler (output shafts, machines), without the coupler
     */
    public CouplerSceneHelper(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos coupler,
                              Selection inputSide, Selection outputSide) {
        this.scene = scene;
        this.util = util;
        this.coupler = coupler;
        this.inputSide = inputSide;
        this.outputSide = outputSide;
    }

    // ---- Showing blocks -----------------------------------------------------------------------------------------

    /** Drops one block into the scene from above. */
    public void show(int x, int y, int z) {
        show(util.select().position(x, y, z));
    }

    /** Drops a selection into the scene from above. */
    public void show(Selection selection) {
        scene.world().showSection(selection, Direction.DOWN);
    }

    // ---- Texts --------------------------------------------------------------------------------------------------

    /**
     * Outlines {@code target} and shows {@code text} next to it for {@code ticks}. Returns the builder, so you can
     * still chain {@code .placeNearTarget()}, {@code .attachKeyFrame()}... Each call adds one lang key to the scene:
     * avoid calling it in a loop.
     */
    public TextElementBuilder explain(Selection target, int ticks, PonderPalette color, String text) {
        return scene.overlay().showOutlineWithText(target, ticks)
                .colored(color)
                .text(text);
    }

    /** Same as {@link #explain(Selection, int, PonderPalette, String)}, pointing at the coupler. */
    public TextElementBuilder explainCoupler(int ticks, PonderPalette color, String text) {
        return explain(util.select().position(coupler), ticks, color, text);
    }

    /** Shows a text, then waits until it disappears (plus a short pause), so the next one never overlaps it. */
    public void explainAndWait(Selection target, int ticks, PonderPalette color, String text) {
        explain(target, ticks, color, text);
        scene.idle(ticks + 10);
    }

    /** Ponder's colour for a speed, like Create's speed levels. */
    public static PonderPalette colorFor(float rpm) {
        float abs = Math.abs(rpm);
        return abs < 32 ? PonderPalette.SLOW : abs < 128 ? PonderPalette.MEDIUM : PonderPalette.FAST;
    }

    // ---- Speeds -------------------------------------------------------------------------------------------------

    /** Input side and the copper rotor, at once. */
    public void setInput(float rpm) {
        scene.world().setKineticSpeed(inputSide, rpm);
        scene.world().modifyBlockEntityNBT(util.select().position(coupler), HydraulicCouplerBlockEntity.class,
                nbt -> nbt.putFloat("InputSpeed", rpm));
    }

    /** Brass rotor (the coupler's own speed) and the output side, at once. */
    public void setOutput(float rpm) {
        scene.world().setKineticSpeed(util.select().position(coupler), rpm);
        scene.world().setKineticSpeed(outputSide, rpm);
    }

    /**
     * Moves the output from {@code from} to {@code to} over {@code ticks}, one step every {@code stepTicks}
     * (2 to 3 looks continuous), following {@code curve} (e.g. {@link #EASE_IN_OUT}). Takes {@code ticks} of scene time.
     */
    public void ramp(float from, float to, int ticks, int stepTicks, DoubleUnaryOperator curve) {
        animate(from, to, ticks, stepTicks, curve, this::setOutput);
    }

    /**
     * General form of {@link #ramp}: calls {@code apply} with each intermediate speed, so a scene can move several
     * groups of blocks together (e.g. a part turning the other way: {@code rpm -> setKineticSpeed(part, -rpm)}).
     */
    public void animate(float from, float to, int ticks, int stepTicks, DoubleUnaryOperator curve, Consumer<Float> apply) {
        int steps = Math.max(1, ticks / stepTicks);
        for (int i = 1; i <= steps; i++) {
            float progress = (float) curve.applyAsDouble(i / (float) steps);
            apply.accept(Mth.lerp(progress, from, to));
            scene.idle(stepTicks);
        }
    }

    /** Linear {@link #ramp}, one step every 2 ticks. */
    public void ramp(float from, float to, int ticks) {
        ramp(from, to, ticks, 2, LINEAR);
    }
}
