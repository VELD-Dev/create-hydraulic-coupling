package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.velddev.create_hydraulic_coupling.registry.ModBlockEntities;

public class HydraulicCouplerBlock extends DirectionalKineticBlock implements IBE<HydraulicCouplerBlockEntity> {
    public HydraulicCouplerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var clickedFace = context.getClickedFace();
        var clickedPos = context.getClickedPos();
        var lookDir = context.getNearestLookingDirection();
        var player = context.getPlayer();
        var level = context.getLevel();

        var clickedBlockPos = clickedPos.relative(clickedFace.getOpposite());
        var blockstate = level.getBlockState(clickedBlockPos);
        boolean shaftTowardPos = false;
        if(blockstate.getBlock() instanceof IRotate rotate) {
            shaftTowardPos = rotate.hasShaftTowards(level, clickedBlockPos, blockstate, clickedFace);
        }

        Direction output = shaftTowardPos ? clickedFace : lookDir;
        boolean sneaking = player != null && player.isShiftKeyDown();
        if(sneaking) output = output.getOpposite();

        return defaultBlockState().setValue(FACING, output);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING);
    }

    @Override
    public Class<HydraulicCouplerBlockEntity> getBlockEntityClass() {
        return HydraulicCouplerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HydraulicCouplerBlockEntity> getBlockEntityType() {
        return ModBlockEntities.HYDRAULIC_COUPLER.get();
    }
}
