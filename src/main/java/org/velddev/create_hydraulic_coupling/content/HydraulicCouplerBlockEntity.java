package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.velddev.create_hydraulic_coupling.mixins.RotationPropagatorInvoker;

import java.util.ArrayList;
import java.util.Objects;

public class HydraulicCouplerBlockEntity extends GeneratingKineticBlockEntity {
    public enum RampMode {
        LINEAR,
        EASEIN,
        EASEOUT,
        EASEINOUT
    }
    private float generatedSpeed;
    private int rampTicks = 1200;
    private float rate;
    private RampMode rampMode = RampMode.LINEAR;

    public HydraulicCouplerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float capacity = 256;
        this.lastCapacityProvided = capacity;
        return capacity;
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
        rate = compound.getFloat("Rate");
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putFloat("GeneratedSpeed", generatedSpeed);
        compound.putFloat("Rate", rate);
    }

    @Override
    public void tick() {
        super.tick();

        if(level == null || level.isClientSide) return;  // Logic is server-side only (internal server too)

        // Avoids useless calculation with ComputeNext.
        var target = readInputSpeed();
        if(generatedSpeed == target) return;

        float next = computeNext(target);
        if(next != generatedSpeed) {
            // this update is literally cheaper than base Create's
            // (tho it doesn't serves the same goal)
            applySpeed(next);
        }
    }

    private float readInputSpeed() {
        var facing = getBlockState().getValue(HydraulicCouplerBlock.FACING);
        var inputPos = worldPosition.relative(facing.getOpposite());
        var inputCandidate = level != null ? level.getBlockEntity(inputPos) : null;

        // hidden nullcheck too, yay!
        if(!(inputCandidate instanceof KineticBlockEntity kineticBlock)) return 0;

        var candidateState = level.getBlockState(inputPos);
        if(!(candidateState.getBlock() instanceof IRotate rotate)) return 0;

        if(!rotate.hasShaftTowards(level, inputPos, candidateState, facing)) return 0;

        return kineticBlock.getSpeed() * RotationPropagatorInvoker.invokeGetAxisModifier(kineticBlock, facing);
    }

    private float computeNext(float target) {
        if(rampTicks == 0) {
            rate = 0;
            return target;
        }

        var maxSpeed = AllConfigs.server().kinetics.maxRotationSpeed.get();
        var error = target - generatedSpeed;

        switch(rampMode) {
            case LINEAR:
                var rateMax = (float)maxSpeed / rampTicks;
                rate = Math.signum(error) * rateMax;
                break;
            default:
                break;
        }

        if(Math.abs(rate) >= Math.abs(error)) {
            rate = 0;
            return target;
        }

        return generatedSpeed + rate;
    }

    private boolean canScaleInPlace(float old, float next) {
        if(old == 0 || next == 0) return false;
        if(old * next < 0) return false;
        if(hasSource()) return false;
        if(!Objects.equals(network, createNetworkId())) return false;
        return getOrCreateNetwork().sources.size() == 1;
    }

    private void scaleNetwork(float factor) {
        var kineticNetwork = getOrCreateNetwork();
        for(var member : new ArrayList<>(kineticNetwork.members.keySet())) {
            if(member.isRemoved()) continue;

            var previousSpeed = member.getTheoreticalSpeed();
            member.setSpeed(previousSpeed * factor);
            member.onSpeedChanged(previousSpeed);
            member.sendData();
        }
        kineticNetwork.updateNetwork();
    }

    private void applySpeed(float next) {
        float old = getTheoreticalSpeed();
        generatedSpeed = next;
        if(canScaleInPlace(old, next)) {
            scaleNetwork(next / old);
        } else {
            updateGeneratedRotation();
        }
    }
}
