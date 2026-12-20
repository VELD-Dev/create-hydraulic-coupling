package org.velddev.create_hydraulic_coupling.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.content.ExternalLoadNetwork;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity.RampMode;
import org.velddev.create_hydraulic_coupling.registry.ModBlocks;

/**
 * Run with {@code ./gradlew runGameTestServer}. Only loaded when game tests are enabled for this namespace.
 * Layout of one row along +X: creative motor → coupler (input west, output east) → shaft → shaft → encased fan (2 SU/RPM).
 */
@GameTestHolder(Main.MODID)
@PrefixGameTestTemplate(false)
public class CouplerGameTests {

    private static final float RPM = 128;

    /** One motor → coupler → shaft → shaft → fan row, at z = {@code z}. */
    private record Row(int z) {
        BlockPos motor() { return new BlockPos(1, 1, z); }
        BlockPos coupler() { return new BlockPos(2, 1, z); }
        BlockPos shaft() { return new BlockPos(3, 1, z); }
        BlockPos shaft2() { return new BlockPos(4, 1, z); }
        BlockPos fan() { return new BlockPos(5, 1, z); }
    }

    private static final Row ROW = new Row(1);

    private static Row build(GameTestHelper helper, Row row, int rampTicks, RampMode curve, int motorRpm) {
        helper.setBlock(row.motor(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(row.coupler(), ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(row.shaft(), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.setBlock(row.shaft2(), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.setBlock(row.fan(), AllBlocks.ENCASED_FAN.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(row.coupler());
        coupler.getRampTime().setValue(rampTicks);
        coupler.getRampCurve().setValue(curve.ordinal());
        setMotorSpeed(helper, row, motorRpm);
        return row;
    }

    /** The motor's speed setting (a protected field in Create 6.0.0, reached through its behaviour). */
    private static void setMotorSpeed(GameTestHelper helper, Row row, int rpm) {
        CreativeMotorBlockEntity motor = helper.getBlockEntity(row.motor());
        motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue(rpm);
    }

    private static Row build(GameTestHelper helper, int rampTicks, int motorRpm) {
        return build(helper, ROW, rampTicks, RampMode.LINEAR, motorRpm);
    }

    private static float speed(GameTestHelper helper, BlockPos pos) {
        return ((KineticBlockEntity) helper.getBlockEntity(pos)).getSpeed();
    }

    private static float loadOnMotorNetwork(GameTestHelper helper, Row row) {
        KineticBlockEntity motor = helper.getBlockEntity(row.motor());
        HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(row.coupler());
        return ((ExternalLoadNetwork) motor.getOrCreateNetwork()).createHydraulicCoupling$getExternalLoad(coupler);
    }

    /** Linear ramp of 40 ticks: 128 RPM after ~40 ticks; the fan's load reaches the motor network. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rampsUpAndTransmitsLoad(GameTestHelper helper) {
        Row row = build(helper, 40, (int) RPM);

        helper.runAtTickTime(20, () -> {
            float out = Math.abs(speed(helper, row.fan()));
            helper.assertTrue(out > 0.3f * RPM && out < 0.7f * RPM, "output should be about halfway at tick 20, was " + out);
            helper.assertTrue(Math.abs(speed(helper, row.motor())) == RPM, "input side should already be at " + RPM);
        });

        helper.runAtTickTime(55, () -> {
            helper.assertTrue(Math.abs(speed(helper, row.fan())) == RPM, "fan should turn at " + RPM + ", was " + speed(helper, row.fan()));
            float load = loadOnMotorNetwork(helper, row);
            helper.assertTrue(Math.abs(load - 2 * RPM) < 2, "motor network should carry the fan's 256 SU, was " + load);
            helper.succeed();
        });
    }

    /** The ramp time does not depend on the size of the change: 0 → 4 RPM takes the full 40 ticks too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void smallChangeTakesFullRampTime(GameTestHelper helper) {
        Row row = build(helper, 40, 4);

        helper.runAtTickTime(20, () -> {
            float out = Math.abs(speed(helper, row.fan()));
            helper.assertTrue(out > 1 && out < 3, "output should be about 2 RPM at tick 20, was " + out);
        });

        helper.runAtTickTime(55, () -> {
            helper.assertTrue(Math.abs(speed(helper, row.fan())) == 4, "output should be at 4 RPM, was " + speed(helper, row.fan()));
            helper.succeed();
        });
    }

    /** Every curve reaches the input speed, and none overshoots it on the way. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void everyCurveReachesTarget(GameTestHelper helper) {
        RampMode[] modes = RampMode.values();
        Row[] rows = new Row[modes.length];
        for (int i = 0; i < modes.length; i++)
            rows[i] = build(helper, new Row(1 + 2 * i), 40, modes[i], (int) RPM);

        helper.onEachTick(() -> {
            for (int i = 0; i < rows.length; i++) {
                float out = Math.abs(speed(helper, rows[i].fan()));
                helper.assertTrue(out <= RPM, modes[i] + " overshot: " + out);
            }
        });

        helper.runAtTickTime(150, () -> {
            for (int i = 0; i < rows.length; i++) {
                float out = Math.abs(speed(helper, rows[i].fan()));
                helper.assertTrue(out == RPM, modes[i] + " should be at " + RPM + ", was " + out);
            }
            helper.succeed();
        });
    }

    /**
     * Regression: a slow ramp means hundreds of speed updates. Rebuilding the output network on each one made Create
     * see "flickering" and destroy the downstream blocks.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void longRampKeepsDownstreamIntact(GameTestHelper helper) {
        Row row = build(helper, 1200, 256); // 0.21 RPM per tick

        helper.runAtTickTime(400, () -> {
            helper.assertBlockPresent(AllBlocks.SHAFT.get(), row.shaft());
            helper.assertBlockPresent(AllBlocks.SHAFT.get(), row.shaft2());
            helper.assertBlockPresent(AllBlocks.ENCASED_FAN.get(), row.fan());
            float out = Math.abs(speed(helper, row.fan()));
            helper.assertTrue(out > 70 && out < 100, "fan should be at ~85 RPM after 400 ticks, was " + out);
            helper.assertTrue(speed(helper, row.shaft()) == speed(helper, row.coupler()), "shaft and coupler output must match");
            helper.assertTrue(Math.abs(loadOnMotorNetwork(helper, row) - 2 * 256) < 4, "load on input = fan torque × input RPM");
            helper.succeed();
        });
    }

    /** Removing the input source: the output slows down along the ramp without overstressing, then stops. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void coastsDownWhenInputStops(GameTestHelper helper) {
        Row row = build(helper, 40, (int) RPM);

        helper.runAtTickTime(60, () -> helper.setBlock(row.motor(), Blocks.AIR));

        helper.runAtTickTime(80, () -> {
            HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(row.coupler());
            float s = Math.abs(speed(helper, row.fan()));
            helper.assertTrue(s > 0 && s < RPM, "output should be coasting down, was " + s);
            helper.assertFalse(coupler.isOverStressed(), "coasting output must keep its capacity");
        });

        helper.runAtTickTime(110, () -> {
            helper.assertTrue(speed(helper, row.fan()) == 0, "output should have stopped, was " + speed(helper, row.fan()));
            helper.succeed();
        });
    }

    /** Reversing the input: the output goes through 0 to the other direction within one ramp time, without breaking anything. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void reversesWithoutBreaking(GameTestHelper helper) {
        Row row = build(helper, 40, (int) RPM);
        float[] before = new float[1];

        helper.runAtTickTime(60, () -> {
            before[0] = speed(helper, row.fan());
            helper.assertTrue(Math.abs(before[0]) == RPM, "output should be at " + RPM + " before reversing");
            setMotorSpeed(helper, row, (int) -RPM);
        });

        helper.runAtTickTime(80, () -> {
            float mid = speed(helper, row.fan());
            helper.assertTrue(Math.abs(mid) < 0.3f * RPM, "output should be near 0 halfway through the reversal, was " + mid);
        });

        helper.runAtTickTime(110, () -> {
            helper.assertBlockPresent(AllBlocks.SHAFT.get(), row.shaft());
            helper.assertBlockPresent(AllBlocks.ENCASED_FAN.get(), row.fan());
            helper.assertBlockPresent(ModBlocks.HYDRAULIC_COUPLER.get(), row.coupler());
            float after = speed(helper, row.fan());
            helper.assertTrue(after == -before[0], "output should have reversed to " + -before[0] + ", was " + after);
            helper.succeed();
        });
    }

    /**
     * Regression: output connected back to the input (through cogwheels). Once the motor is removed, the loop must
     * coast down and stop instead of driving itself forever.
     * <pre>
     *   z=1: motor → cog → coupler → cog        (cogs mesh with the row below)
     *   z=2:         cog → shaft  → cog
     * </pre>
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void loopBackStopsWithoutSource(GameTestHelper helper) {
        BlockPos motorPos = new BlockPos(0, 1, 1);
        BlockPos inputCog = new BlockPos(1, 1, 1);
        BlockPos couplerPos = new BlockPos(2, 1, 1);
        BlockPos outputCog = new BlockPos(3, 1, 1);
        BlockPos loopShaft = new BlockPos(2, 1, 2);
        var cog = AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);

        helper.setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(inputCog, cog);
        helper.setBlock(couplerPos, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(outputCog, cog);
        helper.setBlock(inputCog.south(), cog);
        helper.setBlock(outputCog.south(), cog);
        HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(couplerPos);
        coupler.getRampTime().setValue(40);
        CreativeMotorBlockEntity motor = helper.getBlockEntity(motorPos);
        motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM);

        // Close the loop once the output has reached the input speed, then remove the source.
        helper.runAtTickTime(60, () -> helper.setBlock(loopShaft, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X)));
        helper.runAtTickTime(80, () -> helper.setBlock(motorPos, Blocks.AIR));

        helper.runAtTickTime(200, () -> {
            for (BlockPos pos : new BlockPos[] {inputCog, outputCog, inputCog.south(), outputCog.south(), loopShaft})
                helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof KineticBlockEntity,
                        "loop block at " + pos + " should still be there");
            helper.assertBlockPresent(ModBlocks.HYDRAULIC_COUPLER.get(), couplerPos);
            helper.assertTrue(speed(helper, outputCog) == 0, "loop should have stopped, output cog at " + speed(helper, outputCog));
            helper.assertTrue(speed(helper, inputCog) == 0, "loop should have stopped, input cog at " + speed(helper, inputCog));
            helper.succeed();
        });
    }

    /**
     * Regression: two couplers feeding each other (the layout of the edge_case2 Ponder schematic). Each one drives
     * the network the other reads, so once the motor is removed they must coast down instead of turning forever.
     * <pre>
     *   z=1:                cog ← coupler A ← cog         (A outputs west)
     *   z=2: motor → shaft → cog → coupler B → cog → shaft  (B outputs east; cogs mesh with the row above)
     * </pre>
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void twoCouplerCycleStopsWithoutSource(GameTestHelper helper) {
        BlockPos motorPos = new BlockPos(0, 1, 2);
        BlockPos[] shafts = {new BlockPos(1, 1, 2), new BlockPos(5, 1, 2)};
        BlockPos[] cogs = {new BlockPos(2, 1, 2), new BlockPos(4, 1, 2), new BlockPos(2, 1, 1), new BlockPos(4, 1, 1)};
        BlockPos couplerB = new BlockPos(3, 1, 2);
        BlockPos couplerA = new BlockPos(3, 1, 1);
        var cog = AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        var shaft = AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X);

        helper.setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        for (BlockPos pos : shafts)
            helper.setBlock(pos, shaft);
        for (BlockPos pos : cogs)
            helper.setBlock(pos, cog);
        helper.setBlock(couplerB, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(couplerA, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.WEST));
        for (BlockPos pos : new BlockPos[] {couplerA, couplerB})
            ((HydraulicCouplerBlockEntity) helper.getBlockEntity(pos)).getRampTime().setValue(40);
        CreativeMotorBlockEntity motor = helper.getBlockEntity(motorPos);
        motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM);

        helper.runAtTickTime(100, () -> {
            helper.assertTrue(speed(helper, shafts[1]) != 0, "the far shaft should turn while the motor runs");
            helper.setBlock(motorPos, Blocks.AIR);
        });

        helper.runAtTickTime(300, () -> {
            helper.assertBlockPresent(ModBlocks.HYDRAULIC_COUPLER.get(), couplerA);
            helper.assertBlockPresent(ModBlocks.HYDRAULIC_COUPLER.get(), couplerB);
            for (BlockPos pos : shafts)
                helper.assertTrue(speed(helper, pos) == 0, "the cycle should have stopped, shaft at " + pos + " turns at " + speed(helper, pos));
            for (BlockPos pos : cogs)
                helper.assertTrue(speed(helper, pos) == 0, "the cycle should have stopped, cog at " + pos + " turns at " + speed(helper, pos));
            helper.succeed();
        });
    }

    /** Couplers in series are not a loop: motor → coupler → coupler → shaft must keep turning. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void chainedCouplersStillWork(GameTestHelper helper) {
        BlockPos motorPos = new BlockPos(1, 1, 1);
        BlockPos shaftPos = new BlockPos(4, 1, 1);
        helper.setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        for (BlockPos pos : new BlockPos[] {new BlockPos(2, 1, 1), new BlockPos(3, 1, 1)}) {
            helper.setBlock(pos, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
            ((HydraulicCouplerBlockEntity) helper.getBlockEntity(pos)).getRampTime().setValue(20);
        }
        helper.setBlock(shaftPos, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        CreativeMotorBlockEntity motor = helper.getBlockEntity(motorPos);
        motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM);

        helper.runAtTickTime(100, () -> {
            helper.assertTrue(Math.abs(speed(helper, shaftPos)) == RPM, "the last shaft should turn at " + RPM + ", was " + speed(helper, shaftPos));
            helper.succeed();
        });
    }

    /**
     * A second source turning the output the other way: the coupler lets go instead of Create destroying a block.
     * Both sides then turn independently, in opposite directions, and no stress reaches the input network.
     * <pre>  motor → coupler → shaft → shaft ← motor 2 (opposite direction)</pre>
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void opposingOutputSourceDecouples(GameTestHelper helper) {
        Row row = new Row(1);
        BlockPos motor2 = row.shaft().south(); // feeds the gearbox that replaces the first output shaft
        build(helper, row, 20, RampMode.LINEAR, (int) RPM);
        helper.setBlock(row.shaft(), AllBlocks.GEARBOX.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));

        float[] coupled = new float[1];
        helper.runAtTickTime(60, () -> {
            coupled[0] = speed(helper, row.shaft2());
            helper.assertTrue(Math.abs(coupled[0]) == RPM, "output should be at full speed before motor 2 is added");
            helper.assertTrue(loadOnMotorNetwork(helper, row) > 0, "the fan's load should be on the input network");
            helper.setBlock(motor2, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
            CreativeMotorBlockEntity m = helper.getBlockEntity(motor2);
            // Opposite to what the coupler drives into the gearbox
            m.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM * MOTOR2_SIGN);
        });

        helper.runAtTickTime(120, () -> {
            helper.assertBlockPresent(AllBlocks.CREATIVE_MOTOR.get(), motor2);
            helper.assertBlockPresent(AllBlocks.GEARBOX.get(), row.shaft());
            helper.assertBlockPresent(AllBlocks.SHAFT.get(), row.shaft2());
            helper.assertBlockPresent(ModBlocks.HYDRAULIC_COUPLER.get(), row.coupler());
            float in = speed(helper, row.motor());
            float out = speed(helper, row.shaft2());
            helper.assertTrue(in == RPM, "the input should keep turning, was " + in);
            helper.assertTrue(out == -coupled[0], "motor 2 should drive the output the other way, was " + out + " (coupled: " + coupled[0] + ")");
            float load = loadOnMotorNetwork(helper, row);
            helper.assertTrue(load == 0, "no stress should reach the input network, was " + load);
            helper.setBlock(motor2, Blocks.AIR);
        });

        // Second source gone: the coupler engages again and ramps the output back up in the input's direction.
        helper.runAtTickTime(200, () -> {
            float out = speed(helper, row.shaft2());
            helper.assertTrue(out == coupled[0], "output should be coupled again, was " + out + " (coupled: " + coupled[0] + ")");
            helper.assertTrue(loadOnMotorNetwork(helper, row) > 0, "the input network should carry the load again");
            helper.succeed();
        });
    }

    /** Makes motor 2 turn the gearbox against the coupler (with -1 it would simply share the network). */
    private static final int MOTOR2_SIGN = 1;

    // Regression: a clutch toggled quickly during the ramp, then left disengaged, must let the output stop.
    // One row per curve (z = 1..4), all toggled with the same period.
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void clutchToggledEveryTick(GameTestHelper helper) {
        clutchToggling(helper, 1);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void clutchToggledEvery3Ticks(GameTestHelper helper) {
        clutchToggling(helper, 3);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void clutchToggledEvery10Ticks(GameTestHelper helper) {
        clutchToggling(helper, 10);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void clutchToggledEvery20Ticks(GameTestHelper helper) {
        clutchToggling(helper, 20);
    }

    /**
     * Per row: motor → clutch → coupler → shaft → shaft, ramp 40 ticks. The clutches are switched every
     * {@code period} ticks while the couplers ramp, then left disengaged: the outputs must coast down and stop.
     */
    private static void clutchToggling(GameTestHelper helper, int period) {
        RampMode[] curves = RampMode.values();
        int start = 30, end = start + 4 * Math.max(period, 10) + 1;
        for (int z = 1; z <= curves.length; z++) {
            int row = z;
            BlockPos clutchPos = new BlockPos(2, 1, row);
            BlockPos couplerPos = new BlockPos(3, 1, row);
            helper.setBlock(new BlockPos(1, 1, row), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
            helper.setBlock(clutchPos, AllBlocks.CLUTCH.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            helper.setBlock(couplerPos, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
            HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(couplerPos);
            coupler.getRampTime().setValue(40);
            coupler.getRampCurve().setValue(curves[z - 1].ordinal());
            for (int x = 4; x <= 5; x++)
                helper.setBlock(new BlockPos(x, 1, row), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
            CreativeMotorBlockEntity motor = helper.getBlockEntity(new BlockPos(1, 1, row));
            motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM);
            BlockPos power = clutchPos.above();
            for (int t = start; t < end; t += period) {
                boolean disengage = ((t - start) / period) % 2 == 0;
                helper.runAtTickTime(t, () -> helper.setBlock(power, disengage ? Blocks.REDSTONE_BLOCK : Blocks.AIR));
            }
            helper.runAtTickTime(end, () -> helper.setBlock(power, Blocks.REDSTONE_BLOCK)); // left disengaged
        }

        helper.runAtTickTime(end + 40 + 80, () -> {
            StringBuilder failures = new StringBuilder();
            for (int z = 1; z <= curves.length; z++) {
                HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(new BlockPos(3, 1, z));
                float out = speed(helper, new BlockPos(5, 1, z));
                if (out != 0)
                    failures.append(String.format(" [%s: shaft %.3f, coupler %.3f, generated %.3f, source %s]",
                            curves[z - 1], out, coupler.getSpeed(), coupler.getGeneratedSpeed(), coupler.source));
            }
            helper.assertTrue(failures.isEmpty(), "period " + period + ": outputs still turning:" + failures);
            helper.succeed();
        });
    }

    /**
     * Regression: ease-in-out, input cut for 10 ticks near the end of the ramp, then back for good. The output used to
     * oscillate around the input speed forever (its acceleration was scaled on the tiny remaining distance).
     * One row per cut moment (z = 1..6).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void easeInOutSettlesAfterQuickCut(GameTestHelper helper) {
        int[] cutAt = {20, 25, 30, 34, 38, 42};
        for (int i = 0; i < cutAt.length; i++) {
            int z = i + 1;
            BlockPos clutchPos = new BlockPos(2, 1, z);
            BlockPos couplerPos = new BlockPos(3, 1, z);
            helper.setBlock(new BlockPos(1, 1, z), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
            helper.setBlock(clutchPos, AllBlocks.CLUTCH.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            helper.setBlock(couplerPos, ModBlocks.HYDRAULIC_COUPLER.get().defaultBlockState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
            HydraulicCouplerBlockEntity coupler = helper.getBlockEntity(couplerPos);
            coupler.getRampTime().setValue(40);
            coupler.getRampCurve().setValue(RampMode.EASEINOUT.ordinal());
            helper.setBlock(new BlockPos(4, 1, z), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
            CreativeMotorBlockEntity motor = helper.getBlockEntity(new BlockPos(1, 1, z));
            motor.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) RPM);
            BlockPos power = clutchPos.above();
            helper.runAtTickTime(cutAt[i], () -> helper.setBlock(power, Blocks.REDSTONE_BLOCK));
            helper.runAtTickTime(cutAt[i] + 10, () -> helper.setBlock(power, Blocks.AIR));
        }

        helper.runAtTickTime(42 + 10 + 3 * 40, () -> {
            StringBuilder failures = new StringBuilder();
            for (int i = 0; i < cutAt.length; i++) {
                float out = speed(helper, new BlockPos(4, 1, i + 1));
                if (out != RPM)
                    failures.append(" [cut at ").append(cutAt[i]).append(": ").append(out).append("]");
            }
            helper.assertTrue(failures.isEmpty(), "outputs should have settled at " + RPM + ":" + failures);
            helper.succeed();
        });
    }

    /** Ramp 0: the coupler behaves like a plain shaft. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void noRampIsInstant(GameTestHelper helper) {
        Row row = build(helper, 0, (int) RPM);
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(Math.abs(speed(helper, row.fan())) == RPM, "output should be at " + RPM + ", was " + speed(helper, row.fan()));
            helper.succeed();
        });
    }

    /** Only the output face connects: the motor and the output shaft are in different networks. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void splitsNetworks(GameTestHelper helper) {
        Row row = build(helper, 0, (int) RPM);
        helper.runAtTickTime(6, () -> {
            KineticBlockEntity motor = helper.getBlockEntity(row.motor());
            KineticBlockEntity shaft = helper.getBlockEntity(row.shaft());
            helper.assertTrue(motor.network != null && shaft.network != null && !motor.network.equals(shaft.network),
                    "input and output must be separate networks");
            helper.succeed();
        });
    }
}
