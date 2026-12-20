package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.AllShapes;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.velddev.create_hydraulic_coupling.registry.ModBlockEntities;

public class HydraulicCouplerBlock extends DirectionalKineticBlock implements IBE<HydraulicCouplerBlockEntity> {
    private static final VoxelShaper SHAPE = new AllShapes.Builder(makeShape())
            .forDirectional(Direction.NORTH);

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

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(state.getValue(FACING));
    }

    private static VoxelShape makeShape(){
        VoxelShape shape = Shapes.empty();
        shape = Shapes.join(shape, Shapes.box(0.875, 0.875, 0.125, 1, 1, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0, 0.125, 0.125, 0.125, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0.875, 0.125, 0.125, 1, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.875, 0, 0.125, 1, 0.125, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.125, 0.125, 0.875, 0.875, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0, 0.875, 1, 1, 1), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0, 0, 1, 1, 0.125), BooleanOp.OR);

        return shape;
    }
}
