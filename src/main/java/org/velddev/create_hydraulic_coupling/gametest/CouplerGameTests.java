package org.velddev.create_hydraulic_coupling.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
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
