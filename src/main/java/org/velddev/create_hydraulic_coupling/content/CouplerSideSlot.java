package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Value box on the four side faces of the coupler (the faces parallel to the shaft),
 * shifted along the shaft axis so that two settings can sit side by side.
 */
public class CouplerSideSlot extends ValueBoxTransform.Sided {

    /** Shift in pixels along FACING: positive towards the output (brass), negative towards the input (copper). */
    private final float shift;

    public CouplerSideSlot(float shift) {
        this.shift = shift;
    }

    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(8, 8, 14.5); // centre of the face, just in front of the casing body (inset 2 px)
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Vec3 centre = super.getLocalOffset(level, pos, state); // centre of the side being looked at
        Direction facing = state.getValue(HydraulicCouplerBlock.FACING);
        return centre.add(Vec3.atLowerCornerOf(facing.getNormal()).scale(shift / 16f));
    }

    @Override
    protected boolean isSideActive(BlockState state, Direction direction) {
        return direction.getAxis() != state.getValue(HydraulicCouplerBlock.FACING).getAxis();
    }

    @Override
    public float getScale() {
        return .4f; // 6.4 px instead of 8, leaves a gap between the two boxes
    }
}
