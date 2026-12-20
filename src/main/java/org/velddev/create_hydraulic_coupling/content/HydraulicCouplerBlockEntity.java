package org.velddev.create_hydraulic_coupling.content;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.velddev.create_hydraulic_coupling.mixins.RotationPropagatorInvoker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class HydraulicCouplerBlockEntity extends GeneratingKineticBlockEntity {
    public enum RampMode implements INamedIconOptions {
        LINEAR(AllIcons.I_3x3, "linear"),
        EASEIN(AllIcons.I_ACTIVE, "ease_in"),
        EASEOUT(AllIcons.I_ADD_INVERTED_ATTRIBUTE, "ease_out"),
        EASEINOUT(AllIcons.I_ARM_FORCED_ROUND_ROBIN, "ease_in_out");

        private final AllIcons icon;
        private final String key;

        RampMode(AllIcons icon, String key) {
            this.icon = icon;
            this.key = key;
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return key;
        }
    }

    public class RampCurveBehaviour extends ScrollOptionBehaviour<RampMode> {
        public static final BehaviourType<RampCurveBehaviour> TYPE = new BehaviourType<>("ramp_curve");

        public RampCurveBehaviour(Component label, SmartBlockEntity be, ValueBoxTransform slot) {
            super(HydraulicCouplerBlockEntity.RampMode.class, label, be, slot);
        }

        @Override
        public BehaviourType<?> getType() { return TYPE; }

        @Override
        public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
            nbt.putInt("RampCurve", value);   // own key; no super.write, which would write "ScrollValue"
        }

        @Override
        public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
            value = nbt.getInt("RampCurve");
        }

        @Override
        public String getClipboardKey() { return "RampCurve"; }
    }

    private RampCurveBehaviour rampCurve;
    private RampTimeBehaviour rampTime;
    private float generatedSpeed;
    private int rampTicks = 1200;
    private float rate;
    private static final float SNAP = 0.05f;
    private int settleTicks;
    // added after noticing a bug caused by the updating of the
    // network happening too often during level loading

    public HydraulicCouplerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        rampCurve = new RampCurveBehaviour(
                Component.translatable("create_hydraulic_coupling.ramp_curve"),
                this,
                new CenteredSideValueBoxTransform((state, dir) -> dir.getAxis() != state.getValue(HydraulicCouplerBlock.FACING).getAxis())
        );
        behaviours.add(rampCurve);
        rampTime = new RampTimeBehaviour(
                Component.translatable("create_hydraulic_coupling.ramp_time"),
                this,
                new CenteredSideValueBoxTransform((state, dir) -> dir.getAxis() != state.getValue(HydraulicCouplerBlock.FACING).getAxis())
        );
        behaviours.add(rampTime.withFormatter(RampTimeBehaviour::format));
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

        if(!clientPacket) settleTicks = 40; // 40 ticks just for safety margin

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

        if(settleTicks > 0) {
            settleTicks--;
            if(settleTicks == 0 && generatedSpeed != 0 && !hasSource()) {
                detachKinetics();   // releases the whole output network: every member goes back to 0 and loses its source
                attachKinetics();   // re-propagates from the coupler, block by block through the world
            }
            return;
        }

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

        float maxSpeed = AllConfigs.server().kinetics.maxRotationSpeed.get();
        var error = target - generatedSpeed;

        float rateMax;
        float accel;
        switch(rampCurve.get()) {
            case LINEAR:
                rateMax = maxSpeed / rampTicks;
                rate = Math.signum(error) * rateMax;
                break;
            case EASEIN:
                accel = 2 * maxSpeed / (rampTicks * (float)rampTicks);
                if(rate * error <= 0)
                    rate = Math.signum(error) * accel;
                else
                    rate += Math.signum(error) * accel;
                break;
            case EASEOUT:
                float tau = rampTicks / 5f;
                rate = error / tau;
                break;
            case EASEINOUT:
                rateMax = maxSpeed / (0.75f * rampTicks);
                accel = 4 * rateMax / rampTicks;
                float dir = Math.signum(error);
                float brakingDistance = rate * rate / (2 * accel);

                if(rate * dir < 0) {
                    // moving away, brake first
                    rate += dir * accel;
                } else if(Math.abs(error) <= brakingDistance) {
                    // close enough, brake
                    rate -= dir * accel;
                } else {
                    rate = dir * Math.min(Math.abs(rate) + accel, rateMax);
                }
                break;
        }

        if(Math.abs(rate) >= Math.abs(error) || Math.abs(error) < SNAP) {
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
