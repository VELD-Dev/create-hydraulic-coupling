package org.velddev.create_hydraulic_coupling.client;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.Direction;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

import java.util.function.Consumer;

/**
 * Flywheel visual. The input half (shaft + copper rotor) turns at the input speed,
 * the output half (brass rotor + shaft) at the output speed. Casing and joint are in the static block model.
 */
public class CouplerVisual extends KineticBlockEntityVisual<HydraulicCouplerBlockEntity> {

    private final RotatingInstance inputShaft;
    private final RotatingInstance inputRotor;
    private final RotatingInstance outputRotor;
    private final RotatingInstance outputShaft;

    public CouplerVisual(VisualizationContext context, HydraulicCouplerBlockEntity be, float partialTick) {
        super(context, be, partialTick);
        Direction output = be.getOutputSide();
        Direction input = output.getOpposite();
        inputShaft = create(AllPartialModels.SHAFT_HALF, input);
        inputRotor = create(CouplerPartials.INPUT_ROTOR, input);
        outputRotor = create(CouplerPartials.OUTPUT_ROTOR, input);
        outputShaft = create(AllPartialModels.SHAFT_HALF, output);
        update(partialTick);
    }

    /** {@code towards}: where the partial's SOUTH side must point. */
    private RotatingInstance create(PartialModel partial, Direction towards) {
        return instancerProvider().instancer(AllInstanceTypes.ROTATING, Models.partial(partial))
                .createInstance()
                .rotateToFace(Direction.SOUTH, towards)
                .setPosition(getVisualPosition());
    }

    @Override
    public void update(float partialTick) {
        float in = blockEntity.getInputSpeed();
        Direction.Axis axis = rotationAxis();
        float inputOffset = KineticBlockEntityVisual.rotationOffset(blockState, axis, pos) + blockEntity.getInputAngleOffset();
        inputShaft.setup(blockEntity, in).setRotationOffset(inputOffset).setChanged();
        inputRotor.setup(blockEntity, in).setRotationOffset(inputOffset).setChanged();
        outputRotor.setup(blockEntity).setChanged();
        outputShaft.setup(blockEntity).setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(inputShaft, inputRotor, outputRotor, outputShaft);
    }

    @Override
    protected void _delete() {
        inputShaft.delete();
        inputRotor.delete();
        outputRotor.delete();
        outputShaft.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(inputShaft);
        consumer.accept(inputRotor);
        consumer.accept(outputRotor);
        consumer.accept(outputShaft);
    }
}
