package org.velddev.create_hydraulic_coupling.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.velddev.create_hydraulic_coupling.registry.ModBlocks;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlock;

import java.util.function.Consumer;

public class CouplerScenes {
    public static void intro(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hydraulic_coupler_intro", "Smoothing network rotation speed with the Hydraulic Coupler");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(20);

        BlockPos coupler = util.grid().at(2, 1, 2);
        var inputShafts = util.select().fromTo(3, 1, 2, 4, 1, 2);
        var outputShafts = util.select().fromTo(0, 1, 2, 1, 1, 2);
        var h = new CouplerSceneHelper(scene, util, coupler, inputShafts, outputShafts);

        // Reveal the coupler, then the shafts from the inside out
        h.show(2, 1, 2);
        scene.idle(5);
        h.show(1, 1, 2);
        h.show(3, 1, 2);
        scene.idle(5);
        h.show(0, 1, 2);
        h.show(4, 1, 2);
        scene.idle(5);

        // Explain it splits the network, then each side, one text at a time
        h.explainAndWait(util.select().position(coupler), 3 * 20, PonderPalette.BLUE,
                "The Hydraulic Coupler splits the kinetic network");
        h.explain(inputShafts, 2 * 20, PonderPalette.INPUT, "Input (copper drum side)").placeNearTarget();
        scene.idle(2 * 20 + 10);
        h.explain(outputShafts, 2 * 20, PonderPalette.OUTPUT, "Output (brass drum side)").placeNearTarget();
        scene.idle(2 * 20 + 10);

        // Explain that it smoothes the output
        h.explainCoupler(5 * 20, PonderPalette.BLUE,
                "It smoothes the output to the input rotation speed following the configured curve and time")
                .attachKeyFrame();
        scene.idle(5 * 20 + 10);

        float inputSpeed = 128f;
        int rampTicks = 4 * 20;

        // the input label lasts as long as the ramp, so it is gone when the output label appears.
        h.setInput(inputSpeed);
        scene.effects().rotationSpeedIndicator(new BlockPos(4, 1, 2)); // rotation effect on input shafts
        h.explain(inputShafts, rampTicks, CouplerSceneHelper.colorFor(inputSpeed), "128 RPM").placeNearTarget();
        h.ramp(0, inputSpeed, rampTicks);
        h.explainAndWait(outputShafts, 2 * 20, CouplerSceneHelper.colorFor(inputSpeed), "128 RPM");

        h.setInput(0);
        h.explain(inputShafts, rampTicks, PonderPalette.SLOW, "0 RPM").placeNearTarget();
        h.ramp(inputSpeed, 0, rampTicks, 2, CouplerSceneHelper.EASE_OUT);
        h.explainAndWait(outputShafts, 2 * 20, CouplerSceneHelper.colorFor(0), "0 RPM");

        // Explain that the rotation can't go backwards
        scene.addKeyframe();
        h.explainAndWait(util.select().position(coupler), 3 * 20, PonderPalette.BLUE,
                "But the kinetic only goes one-way");
        h.setInput(0);
        h.setOutput(inputSpeed);
        h.explain(inputShafts, 3 * 20, PonderPalette.SLOW, "0 RPM");
        scene.effects().rotationSpeedIndicator(new BlockPos(0, 1, 2)); // rotation effect on output shafts
        h.explain(outputShafts, 3 * 20, PonderPalette.FAST, "128 RPM");
        scene.idle(3 * 20);

        // Explain decoupling: another source drives the output against the input
        scene.addKeyframe();
        h.setInput(inputSpeed);
        h.setOutput(inputSpeed);
        scene.effects().rotationSpeedIndicator(new BlockPos(4, 1, 2));
        scene.idle(20);
        h.explainAndWait(util.select().position(coupler), 3 * 20, PonderPalette.BLUE,
                "If another source drives the output in the opposite direction...");
        h.setOutput(-inputSpeed);
        scene.effects().rotationSpeedIndicator(new BlockPos(0, 1, 2));
        h.explain(inputShafts, 3 * 20, PonderPalette.FAST, "128 RPM").placeNearTarget();
        h.explain(outputShafts, 3 * 20, PonderPalette.FAST, "-128 RPM").placeNearTarget();
        scene.idle(3 * 20 + 10);
        h.explainAndWait(util.select().position(coupler), 4 * 20, PonderPalette.GREEN,
                "...the coupler lets go: both sides turn freely and no stress reaches the input");
        h.explainAndWait(util.select().position(coupler), 3 * 20, PonderPalette.BLUE,
                "Once that source stops, the output ramps up again");
        h.setInput(0);
        h.setOutput(0);
        scene.idle(10);


        // Explain config
        Vec3 top = util.vector().blockSurface(coupler, Direction.UP).add(0, -1.5f/16f, 0);
        Vec3 curveBox = top.add(4f / 16f, 0, 0);
        Vec3 timeBox = top.add(-4f/16f, 0, 0);

        // curve
        scene.addKeyframe();
        scene.overlay().showFilterSlotInput(curveBox, Direction.UP, 5 * 20);
        scene.overlay().showControls(curveBox, Pointing.DOWN, 5 * 20).rightClick();
        scene.idle(10);
        scene.overlay().showText((int)(5.5f * 20))
                .text("The copper half sets the ramp curve: linear, ease-in, ease-out or ease-in-out")
                .pointAt(curveBox)
                .placeNearTarget();
        scene.idle((int)(6.5f * 20));

        // ramp time
        scene.addKeyframe();
        scene.overlay().showFilterSlotInput(timeBox, Direction.UP, 5 * 20);
        scene.overlay().showControls(timeBox, Pointing.DOWN, 5 * 20).rightClick();
        scene.idle(10);
        scene.overlay().showText((int)(5.5f * 20))
                .text("The brass half sets the ramp time (how long it takes to go from initial speed to input speed)")
                .pointAt(timeBox)
                .placeNearTarget();
        scene.idle((int)(6.5f * 20));
    }

    public static void overstress(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hydraulic_coupler_overstress", "Overstress handling with the Hydraulic Coupler");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(20);

        BlockPos coupler = util.grid().at(2, 1, 2);
        var inputShafts = util.select().fromTo(3, 1, 2, 4, 1, 2);
        var outputShafts = util.select().position(1, 1, 2);
        var outputFan = util.select().position(0, 1, 2);
        var h = new CouplerSceneHelper(scene, util, coupler, inputShafts, outputShafts);

        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(10);
        h.setInput(64);
        h.setOutput(64);
        scene.idle(20);

        // output overstress
        h.explainAndWait(outputFan, 5 * 20, PonderPalette.RED,
                "If the output needs more stress units than the input can spare...");
        h.setOutput(0);
        h.explainAndWait(inputShafts, 5 * 20, PonderPalette.GREEN,
                "... the output is decoupled. Only the input keeps turning");
        h.explainAndWait(outputShafts, 5 * 20, PonderPalette.BLUE,
                "Once the load is reduced, the output restarts gently");
        h.ramp(0, 64, 2 * 20);
        scene.idle(20);

        // input overstress
        scene.addKeyframe();
        h.explainAndWait(inputShafts, 5 * 20, PonderPalette.RED,
                "If the input network is overstressed...");
        h.setInput(0);
        h.setOutput(0);
        h.explainAndWait(util.select().position(coupler), 5 * 20, PonderPalette.RED,
                "... the output stops at once, without a ramp");
    }

    /**
     * Schematic edge_case: input shaft (x=4) → cog → coupler (output west) → cog → output shaft (x=0),
     * and behind them (z=1) cog → shaft → cog, ready to connect the output back to the input.
     */
    public static void loopBack(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hydraulic_coupler_loop", "Edge Cases: No perpetual motion :(");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(20);

        BlockPos coupler = util.grid().at(2, 1, 2);
        var inputSide = util.select().fromTo(3, 1, 2, 4, 1, 2);
        var outputSide = util.select().fromTo(0, 1, 2, 1, 1, 2);
        var loopRow = util.select().fromTo(1, 1, 1, 3, 1, 1);
        var source = util.select().position(4, 1, 2);
        var h = new CouplerSceneHelper(scene, util, coupler, inputSide, outputSide);

        float speed = 64f;
        int rampTicks = 2 * 20;

        // The usual setup: the output follows the input along the ramp
        scene.world().showSection(util.select().fromTo(0, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.idle(15);
        h.setInput(speed);
        scene.effects().rotationSpeedIndicator(new BlockPos(4, 1, 2));
        h.ramp(0, speed, rampTicks);
        scene.idle(10);

        // Meshing cogs reverse the direction: the loop row turns the other way.
        // Everything the input network drives once the loop is closed:
        Consumer<Float> wholeLoop = rpm -> {
            h.setInput(rpm);
            h.setOutput(rpm);
            scene.world().setKineticSpeed(loopRow, -rpm);
        };

        // Close the loop
        scene.addKeyframe();
        scene.world().setKineticSpeed(loopRow, -speed);
        scene.world().showSection(loopRow, Direction.DOWN);
        scene.idle(15);
        h.explainAndWait(loopRow, 60, PonderPalette.RED,
                "If the output is connected back to the input, both sides become a single network");
        h.explainAndWait(util.select().position(coupler), 70, PonderPalette.BLUE,
                "The input network takes over: the coupler is fully coupled, like a plain shaft");

        // Speed changes now go through at once
        scene.addKeyframe();
        wholeLoop.accept(2 * speed);
        scene.effects().rotationSpeedIndicator(new BlockPos(0, 1, 2));
        h.explainAndWait(outputSide, 60, PonderPalette.MEDIUM,
                "Speed changes now reach the output at once, without a ramp");

        // Removing the source: the loop cannot drive itself
        scene.addKeyframe();
        scene.world().hideSection(source, Direction.UP);
        scene.idle(10);
        wholeLoop.accept(0f);
        h.explainAndWait(util.select().position(coupler), 70, PonderPalette.GREEN,
                "Without a source, the loop does not drive itself: it stops like any other network");

        // Second case: two couplers feeding each other. The loop row's shaft becomes a coupler facing east:
        // it reads the output cog (1,1,1) and drives the cog (3,1,1), which drives the first coupler's input.
        BlockPos coupler2 = util.grid().at(2, 1, 1);
        var input2 = util.select().position(1, 1, 1);
        var output2 = util.select().position(3, 1, 1);
        scene.addKeyframe();
        scene.world().setBlock(coupler2, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState()
                .setValue(HydraulicCouplerBlock.FACING, Direction.EAST), true);
        scene.idle(10);
        h.explainAndWait(util.select().position(coupler2), 70, PonderPalette.BLUE,
                "With a second coupler in the loop, each coupler drives the network the other one reads");

        // Everything one source drives through both couplers (the loop row turns the other way)
        Consumer<Float> bothCouplers = rpm -> {
            h.setOutput(rpm);
            scene.world().setKineticSpeed(input2, -rpm);
            scene.world().setKineticSpeed(output2, -rpm);
            scene.world().setKineticSpeed(util.select().position(coupler2), -rpm);
            scene.world().modifyBlockEntityNBT(util.select().position(coupler2), HydraulicCouplerBlockEntity.class,
                    nbt -> nbt.putFloat("InputSpeed", -rpm));
        };

        // Bring the source back: both couplers ramp up together
        scene.world().showSection(source, Direction.DOWN);
        scene.idle(10);
        h.setInput(speed);
        scene.effects().rotationSpeedIndicator(new BlockPos(4, 1, 2));
        h.animate(0, speed, rampTicks, 2, CouplerSceneHelper.LINEAR, bothCouplers);
        scene.idle(20);

        // Remove it again: neither coupler can keep the other going
        scene.addKeyframe();
        scene.world().hideSection(source, Direction.UP);
        scene.idle(10);
        h.explain(util.select().fromTo(1, 1, 1, 3, 1, 2), rampTicks + 20, PonderPalette.GREEN,
                "Without a real source, both couplers slow down along their ramp and stop");
        h.animate(speed, 0, rampTicks, 2, CouplerSceneHelper.LINEAR, rpm -> {
            bothCouplers.accept(rpm);
            h.setInput(rpm); // the first coupler's input is now driven by the second coupler
        });
        scene.idle(30);
    }
}
