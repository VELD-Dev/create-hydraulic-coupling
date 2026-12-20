package org.velddev.create_hydraulic_coupling.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

/** Fallback when Flywheel visualization is unavailable. Same parts and speeds as {@link CouplerVisual}. */
public class CouplerRenderer extends SafeBlockEntityRenderer<HydraulicCouplerBlockEntity> {

    public CouplerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(HydraulicCouplerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel()))
            return;
        VertexConsumer vb = buffer.getBuffer(RenderType.cutoutMipped());
        Direction output = be.getOutputSide();
        Direction input = output.getOpposite();
        Direction.Axis axis = output.getAxis();
        float in = be.getInputSpeed();
        float out = be.getSpeed();
        float inOffset = KineticBlockEntityVisual.rotationOffset(be.getBlockState(), axis, be.getBlockPos()) + be.getInputAngleOffset();
        float outOffset = KineticBlockEntityRenderer.getRotationOffsetForPosition(be, be.getBlockPos(), axis);
        render(be, AllPartialModels.SHAFT_HALF, input, axis, in, inOffset, light, ms, vb);
        render(be, CouplerPartials.INPUT_ROTOR, input, axis, in, inOffset, light, ms, vb);
        render(be, CouplerPartials.OUTPUT_ROTOR, input, axis, out, outOffset, light, ms, vb);
        render(be, AllPartialModels.SHAFT_HALF, output, axis, out, outOffset, light, ms, vb);
    }

    /** {@code towards}: where the partial's SOUTH side must point. */
    private static void render(HydraulicCouplerBlockEntity be, PartialModel partial, Direction towards, Direction.Axis axis,
                               float speed, float offset, int light, PoseStack ms, VertexConsumer vb) {
        SuperByteBuffer buffer = CachedBuffers.partialFacing(partial, be.getBlockState(), towards);
        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        float angle = ((time * speed * 3f / 10 + offset) % 360) / 180 * (float) Math.PI;
        KineticBlockEntityRenderer.kineticRotationTransform(buffer, be, axis, angle, light).renderInto(ms, vb);
    }
}
