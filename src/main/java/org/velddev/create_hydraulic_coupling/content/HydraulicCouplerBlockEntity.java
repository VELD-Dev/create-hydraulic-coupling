package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import org.velddev.create_hydraulic_coupling.gui.CouplerIcon;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.velddev.create_hydraulic_coupling.Config;
import org.velddev.create_hydraulic_coupling.ModLang;
import org.velddev.create_hydraulic_coupling.client.RotationClock;
import org.velddev.create_hydraulic_coupling.mixins.RotationPropagatorInvoker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The Hydraulic Coupler. {@code FACING} is the output side (brass); the input side (copper) is the opposite face.
 *
 * <h2>Two networks, one block</h2>
 * A Create block entity belongs to one kinetic network only. The coupler belongs to the <b>output</b> network, as its
 * rotation source. On the input side it does not connect: it reads the speed of the adjacent block, and adds its
 * load to that block's network through {@link ExternalLoadNetwork} (a mixin on {@code KineticNetwork}).
 *
 * <h2>Stress</h2>
 * Torque-based, like a real fluid coupling (Create's stress is per RPM): the output offers the input network's free
 * torque as capacity, and the input network carries the output's torque times the input speed.
 *
 * <h2>Overstress</h2>
 * <ul>
 *   <li>Input overstressed: the output stops at once.</li>
 *   <li>Output overstressed: only the output network stops. The ramp falls back to one step of speed, so the output
 *       restarts softly once the overload is removed.</li>
 * </ul>
 */
public class HydraulicCouplerBlockEntity extends GeneratingKineticBlockEntity {
    public enum RampMode implements INamedIconOptions {
        LINEAR(CouplerIcon.CURVE_LINEAR, "linear"),
        EASEIN(CouplerIcon.CURVE_EASE_IN, "ease_in"),
        EASEOUT(CouplerIcon.CURVE_EASE_OUT, "ease_out"),
        EASEINOUT(CouplerIcon.CURVE_EASE_IN_OUT, "ease_in_out");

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
            // Create prefixes "create." when displaying it: the lang key is create.create_hydraulic_coupling.ramp_curve.<key>
            return "create_hydraulic_coupling.ramp_curve." + key;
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

    private static final float SNAP = 0.05f;
    private static final float EPSILON = 0.005f;

    private RampCurveBehaviour rampCurve;
    private RampTimeBehaviour rampTime;

    // Server state
    /** Internal ramp position (RPM). Advances every tick. */
    private float rampSpeed;
    /** Speed given to Create. Follows {@link #rampSpeed}, at most every {@link Config#SPEED_UPDATE_INTERVAL} ticks. */
    private float generatedSpeed;
    private float rate;
    /** Target the current ramp was started for. */
    private float rampTarget;
    /**
     * Speed change (RPM) the ramp time is measured against, fixed when the target changes: the distance from the
     * current speed to the target. Every change takes the full ramp time: 0 → 4 RPM, 0 → 128 RPM, stopping from
     * 128 RPM and reversing from 128 to -128 RPM alike.
     */
    private float rampReference;
    /** Stress capacity per RPM offered to the output network. Kept while the input is not turning. */
    private float torqueCapacity;
    private int ticksSinceSpeedUpdate;
    // added after noticing a bug caused by the updating of the
    // network happening too often during level loading
    private int settleTicks;
    /** Speed of each output network member per RPM of this coupler, for in-place speed changes. Not saved. */
    private @Nullable Map<KineticBlockEntity, Float> memberRatios;
    /** Set when an opposite-direction source clashed with the output network; handled on the next tick. */
    private boolean decouplePending;
    /** A block of the network that clashed with the output; it takes the output over once this coupler lets go. */
    private @Nullable BlockPos opposingBlock;
    /** True while this coupler releases its output network (see {@link #isReleasing}). */
    private boolean releasing;
    /** Input network currently carrying this coupler's load. */
    private @Nullable KineticNetwork loadNetwork;

    // Synced to clients (rendering, goggles)
    private float inputSpeed;
    private boolean inputOverStressed;
    /** Client only: keeps the input rotor's drawn angle continuous when the input speed changes. */
    private float inputAngleOffset;

    public HydraulicCouplerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        rampCurve = new RampCurveBehaviour(
                Component.translatable("create_hydraulic_coupling.ramp_curve"),
                this,
                new CouplerSideSlot(-4) // input half (copper)
        );
        behaviours.add(rampCurve);
        rampTime = new RampTimeBehaviour(
                Component.translatable("create_hydraulic_coupling.ramp_time"),
                this,
                new CouplerSideSlot(4) // output half (brass)
        );
        behaviours.add(rampTime.withFormatter(RampTimeBehaviour::format));
    }

    // ---- Sides --------------------------------------------------------------------------------------------------

    public Direction getOutputSide() {
        return getBlockState().getValue(HydraulicCouplerBlock.FACING);
    }

    public Direction getInputSide() {
        return getOutputSide().getOpposite();
    }

    /** The kinetic block on the input side, if it exposes a shaft towards the coupler. */
    private @Nullable KineticBlockEntity getUpstream() {
        if (level == null)
            return null;
        BlockPos inputPos = worldPosition.relative(getInputSide());
        BlockState candidateState = level.getBlockState(inputPos);
        if (!(candidateState.getBlock() instanceof IRotate rotate))
            return null;
        if (!rotate.hasShaftTowards(level, inputPos, candidateState, getOutputSide()))
            return null;
        BlockEntity candidate = level.getBlockEntity(inputPos);
        return candidate instanceof KineticBlockEntity kbe ? kbe : null;
    }

    /** Speed the upstream block conveys through its face towards the coupler (gearboxes, gearshifts...). */
    private float faceModifier(KineticBlockEntity upstream) {
        return RotationPropagatorInvoker.invokeGetAxisModifier(upstream, getOutputSide());
    }

    // ---- Create hooks -------------------------------------------------------------------------------------------

    @Override
    public float getGeneratedSpeed() {
        if (!(getBlockState().getBlock() instanceof HydraulicCouplerBlock))
            return 0;
        return generatedSpeed;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = torqueCapacity;
        return torqueCapacity;
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = 0;
        return 0;
    }

    /** Used by the network mixin to drop loads of couplers that were removed or now feed from another network. */
    public boolean isStillLoading(KineticNetwork network) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this && loadNetwork == network;
    }

    // ---- Persistence --------------------------------------------------------------------------------------------

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        float previousInputSpeed = inputSpeed;
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
        rampSpeed = compound.contains("RampSpeed") ? compound.getFloat("RampSpeed") : generatedSpeed;
        rate = compound.getFloat("Rate");
        rampTarget = compound.getFloat("RampTarget");
        rampReference = compound.getFloat("RampReference");
        torqueCapacity = compound.getFloat("TorqueCapacity");
        inputSpeed = compound.getFloat("InputSpeed");
        inputOverStressed = compound.getBoolean("InputOverStressed");

        if(!clientPacket) settleTicks = 40; // 40 ticks just for safety margin

        if (level != null && level.isClientSide)
            inputAngleOffset = RotationClock.compensate(inputAngleOffset, previousInputSpeed, inputSpeed, level);
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putFloat("GeneratedSpeed", generatedSpeed);
        compound.putFloat("RampSpeed", rampSpeed);
        compound.putFloat("Rate", rate);
        compound.putFloat("RampTarget", rampTarget);
        compound.putFloat("RampReference", rampReference);
        compound.putFloat("TorqueCapacity", torqueCapacity);
        compound.putFloat("InputSpeed", inputSpeed);
        compound.putBoolean("InputOverStressed", inputOverStressed);
    }

    // ---- Logic --------------------------------------------------------------------------------------------------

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

        KineticBlockEntity upstream = getUpstream();
        float modifier = upstream == null ? 0 : faceModifier(upstream);
        // Perpetual motion guard: the input must ultimately come from a real source, not only from couplers
        // (this one included). Otherwise treat it as lost: the loop coasts down along the ramp and stops.
        boolean loop = upstream != null && !isDrivenByRealSource(upstream);
        KineticBlockEntity driver = loop ? null : upstream;
        boolean hardStop = driver != null && driver.isOverStressed();
        float target = driver == null || hardStop ? 0 : driver.getTheoreticalSpeed() * modifier;

        KineticNetwork upstreamNetwork = driver != null && driver.hasNetwork() ? driver.getOrCreateNetwork() : null;
        if (upstreamNetwork != loadNetwork) {
            setLoad(0);
            loadNetwork = upstreamNetwork;
        }

        int rampTicks = Math.min(rampTime.getValue(), Config.COUPLER_MAX_TIME.get());

        // Output driven the other way by another source: stay disengaged (generate nothing, pass no stress)
        // until that source goes away, then ramp up again from 0.
        boolean decoupled = decouplePending || (target != 0 && isOutputDrivenAgainst(target));
        if (decouplePending) {
            decouplePending = false;
            release();
        }

        // 1. Ramp
        boolean softRestart = false;
        if (hardStop || decoupled) {
            rate = 0;
            rampSpeed = 0;
        } else if (isOverStressed() && generatedSpeed != 0 && rampTicks > 0) {
            // Output overloaded: hold at one step in the current direction until the overload is removed.
            float step = AllConfigs.server().kinetics.maxRotationSpeed.get() / (float) rampTicks;
            float held = Math.signum(generatedSpeed) * Math.min(Math.abs(generatedSpeed), step);
            softRestart = held != rampSpeed;
            rate = 0;
            rampSpeed = held;
        } else if (rampSpeed != target) {
            if (target != rampTarget || rampReference <= 0) {
                rampTarget = target;
                rampReference = Math.abs(target - rampSpeed);
                // Ease-in-out keeps its current rate across a target change and scales its acceleration on the
                // reference. A target change close to the current speed (e.g. a clutch switched off and quickly
                // back on) gave a tiny acceleration that could not absorb that rate: the output overshot and
                // oscillated around the input forever. Keep the reference large enough for the current rate.
                if (rampCurve.get() == RampMode.EASEINOUT && rampTicks > 0)
                    rampReference = Math.max(rampReference, Math.abs(rate) * rampTicks);
            }
            rampSpeed = computeNext(target, rampTicks);
        }

        // 2. Torque the input network can give (kept while the input is not turning, e.g. while coasting down)
        float newCapacity = torqueCapacity;
        if (loadNetwork != null && target != 0) {
            ExternalLoadNetwork net = (ExternalLoadNetwork) loadNetwork;
            float free = net.createHydraulicCoupling$getCapacity() - net.createHydraulicCoupling$getStress()
                    + net.createHydraulicCoupling$getExternalLoad(this);
            newCapacity = Math.max(0, free) / Math.abs(target);
        }
        if (decoupled)
            newCapacity = 0;

        // 3. Hand the speed to Create, at most every SPEED_UPDATE_INTERVAL ticks while ramping
        ticksSinceSpeedUpdate++;
        boolean applyNow = rampSpeed != generatedSpeed && (hardStop || softRestart || rampSpeed == target
                || rampSpeed == 0 || ticksSinceSpeedUpdate >= Config.SPEED_UPDATE_INTERVAL.get());
        if (applyNow) {
            torqueCapacity = newCapacity;
            ticksSinceSpeedUpdate = 0;
            // this update is literally cheaper than base Create's
            // (tho it doesn't serves the same goal)
            applySpeed(rampSpeed);
        } else if (changed(newCapacity, torqueCapacity)) {
            torqueCapacity = newCapacity;
            if (hasNetwork() && isSource())
                getOrCreateNetwork().updateCapacityFor(this, calculateAddedStressCapacity());
            setChanged();
        }

        // 4. Put the output's torque on the input network
        setLoad(decoupled ? 0 : computeDownstreamTorque() * Math.abs(target));

        // 5. Sync what clients display
        float shownInput = upstream == null ? 0 : upstream.getSpeed() * modifier;
        if (shownInput != inputSpeed || hardStop != inputOverStressed) {
            inputSpeed = shownInput;
            inputOverStressed = hardStop;
            sendData();
        }
    }

    private float computeNext(float target, int rampTicks) {
        if(rampTicks == 0) {
            rate = 0;
            return target;
        }

        // The ramp time is the time to cover the reference change (see rampReference).
        float maxSpeed = rampReference;
        var error = target - rampSpeed;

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

        return rampSpeed + rate;
    }

    /**
     * Called (by RotationPropagatorMixin) when a source turning the other way clashes with this coupler's output
     * network, instead of Create destroying a block. The coupler lets go on its next tick, outside Create's
     * propagation.
     */
    public void decouple(BlockPos opposing) {
        decouplePending = true;
        opposingBlock = opposing;
    }

    /**
     * Lets go of the output network so that the other source can take it over:
     * <ol>
     *   <li>Detach while still turning: Create clears the blocks this coupler drove and re-propagates the other
     *       source through them. That propagation reaches this coupler while it still has its old speed; the
     *       mixin ignores that clash because {@link #isReleasing} is true.</li>
     *   <li>Stop and leave the old network.</li>
     *   <li>Re-attach at 0 RPM: the other source now drives this coupler like any shaft.</li>
     * </ol>
     */
    private void release() {
        rate = 0;
        rampSpeed = 0;
        generatedSpeed = 0;
        memberRatios = null;
        if (getTheoreticalSpeed() == 0 || hasSource())
            return; // not driving anything
        releasing = true;
        try {
            detachKinetics();
        } finally {
            releasing = false;
        }
        float previous = getSpeed();
        setSpeed(0);
        setNetwork(null);
        onSpeedChanged(previous);
        sendData();
        attachKinetics();

        // Create only re-propagates from blocks that have a source, which a motor does not: start the clashing
        // network's propagation again so it takes the output over (otherwise the output would stay still, the
        // coupler would ramp up again and clash again every tick).
        BlockPos opposing = opposingBlock;
        opposingBlock = null;
        if (opposing != null && level.getBlockEntity(opposing) instanceof KineticBlockEntity other
                && other.getTheoreticalSpeed() != 0)
            RotationPropagator.handleAdded(level, opposing, other);
    }

    /** See {@link #release()}. */
    public boolean isReleasing() {
        return releasing;
    }

    /**
     * Whether the block on the output face turns against {@code target}, driven by something other than this
     * coupler: another source has taken the output the other way.
     */
    private boolean isOutputDrivenAgainst(float target) {
        if (level == null)
            return false;
        // Once released, the other network drives this coupler through its output face like a shaft.
        if (hasSource() && getSpeed() != 0 && Math.signum(getSpeed()) == -Math.signum(target))
            return true;
        Direction output = getOutputSide();
        BlockPos outputPos = worldPosition.relative(output);
        BlockState state = level.getBlockState(outputPos);
        if (!(state.getBlock() instanceof IRotate rotate) || !rotate.hasShaftTowards(level, outputPos, state, output.getOpposite()))
            return false;
        if (!(level.getBlockEntity(outputPos) instanceof KineticBlockEntity neighbour) || neighbour.network == null)
            return false;
        if (Objects.equals(neighbour.network, createNetworkId()))
            return false; // driven by this coupler
        float conveyed = neighbour.getTheoreticalSpeed()
                * RotationPropagatorInvoker.invokeGetAxisModifier(neighbour, output.getOpposite());
        return conveyed != 0 && Math.signum(conveyed) == -Math.signum(target);
    }

    /** The coupler whose output network {@code be} belongs to, if that network is driven by a coupler. */
    public static @Nullable HydraulicCouplerBlockEntity couplerDriving(@Nullable KineticBlockEntity be) {
        if (be == null || be.network == null || be.getLevel() == null)
            return null;
        // A generator's network id is its own position.
        if (be.getLevel().getBlockEntity(BlockPos.of(be.network)) instanceof HydraulicCouplerBlockEntity coupler
                && coupler.isSource() && Objects.equals(coupler.network, be.network))
            return coupler;
        return null;
    }

    /**
     * Whether {@code upstream} (the block on this coupler's input face) is ultimately driven by something other than
     * couplers. False for loops that would turn forever on their own:
     * <ul>
     *   <li>the output connected back to the input: the input block is in this coupler's own network (the input
     *       face never connects, so sharing a network can only come from a loop);</li>
     *   <li>couplers feeding each other: following each coupler source back to its own input only ever leads to
     *       couplers already visited.</li>
     * </ul>
     * An input that is not turning has no network to check and counts as driven (its speed is 0 anyway).
     */
    private boolean isDrivenByRealSource(KineticBlockEntity upstream) {
        if (upstream.network == null)
            return true;
        if (Objects.equals(upstream.network, network))
            return false;
        Set<HydraulicCouplerBlockEntity> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        visited.add(this);
        return hasRealSource(upstream.getOrCreateNetwork(), visited);
    }

    private static boolean hasRealSource(KineticNetwork net, Set<HydraulicCouplerBlockEntity> visited) {
        for (KineticBlockEntity source : net.sources.keySet()) {
            if (!(source instanceof HydraulicCouplerBlockEntity coupler))
                return true; // a motor, a water wheel...
            if (!visited.add(coupler))
                continue; // already followed: this path is a cycle
            KineticBlockEntity input = coupler.getUpstream();
            if (input == null || input.network == null || Objects.equals(input.network, coupler.network))
                continue;
            if (hasRealSource(input.getOrCreateNetwork(), visited))
                return true;
        }
        return false;
    }

    private static boolean changed(float a, float b) {
        return Math.abs(a - b) > EPSILON * Math.max(1, Math.max(Math.abs(a), Math.abs(b)));
    }

    // ---- Stress -------------------------------------------------------------------------------------------------

    private void setLoad(float stress) {
        if (loadNetwork == null)
            return;
        ExternalLoadNetwork net = (ExternalLoadNetwork) loadNetwork;
        float current = net.createHydraulicCoupling$getExternalLoad(this);
        if (stress <= 0 ? current != 0 : changed(stress, current))
            net.createHydraulicCoupling$setExternalLoad(this, Math.max(0, stress));
    }

    /**
     * Torque (stress per RPM) used by the output network and attributed to this coupler.
     * Zero when the output is stopped or overstressed: a stalled output draws nothing from the input.
     */
    private float computeDownstreamTorque() {
        float rpm = Math.abs(getTheoreticalSpeed());
        if (overStressed || rpm == 0 || !hasNetwork() || capacity <= 0)
            return 0;
        // If other generators also feed the output network, only take our share of its load.
        float ourCapacity = torqueCapacity * Math.abs(getGeneratedSpeed());
        float share = Math.min(1, ourCapacity / capacity);
        return stress * share / rpm;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide) {
            setLoad(0);
            loadNetwork = null;
        }
    }

    // ---- Speed changes ------------------------------------------------------------------------------------------

    private boolean canScaleInPlace(float old, float next) {
        if(old == 0 || next == 0) return false;
        if(old * next < 0) return false;
        if(hasSource()) return false;
        if(!Objects.equals(network, createNetworkId())) return false;
        return getOrCreateNetwork().sources.size() == 1;
    }

    /**
     * Sets every member to {@code its ratio to this coupler × next}. The ratios (1, -1, 2, 0.5... from gears) are
     * measured once and reused: multiplying the current speeds by {@code next / old} on every update would build up
     * float rounding errors, and the output would end slightly off the input speed.
     */
    private void scaleNetwork(float old, float next) {
        var kineticNetwork = getOrCreateNetwork();
        List<KineticBlockEntity> members = new ArrayList<>(kineticNetwork.members.keySet());

        if (memberRatios == null || !areRatiosValid(members, old)) {
            memberRatios = new IdentityHashMap<>();
            for (KineticBlockEntity member : members)
                memberRatios.put(member, member.getTheoreticalSpeed() / old);
        }

        for(var member : members) {
            if(member.isRemoved()) continue;

            var previousSpeed = member.getTheoreticalSpeed();
            member.setSpeed(memberRatios.get(member) * next);
            member.onSpeedChanged(previousSpeed);
            member.sendData();
        }
        kineticNetwork.sources.put(this, calculateAddedStressCapacity()); // the capacity may have changed too
        kineticNetwork.updateNetwork();
    }

    /** The ratios are reused only if the members are the same and still turn at those ratios. */
    private boolean areRatiosValid(List<KineticBlockEntity> members, float old) {
        if (memberRatios.size() != members.size())
            return false;
        for (KineticBlockEntity member : members) {
            Float ratio = memberRatios.get(member);
            if (ratio == null || changed(ratio * old, member.getTheoreticalSpeed()))
                return false;
        }
        return true;
    }

    private void applySpeed(float next) {
        float old = getTheoreticalSpeed();
        generatedSpeed = next;
        if(canScaleInPlace(old, next)) {
            scaleNetwork(old, next);
        } else {
            memberRatios = null;
            updateGeneratedRotation();
        }
    }

    // ---- Settings (used by the game tests) -----------------------------------------------------------------------

    public RampTimeBehaviour getRampTime() {
        return rampTime;
    }

    public RampCurveBehaviour getRampCurve() {
        return rampCurve;
    }

    // ---- Client accessors ---------------------------------------------------------------------------------------

    public float getInputSpeed() {
        return inputSpeed;
    }

    public float getInputAngleOffset() {
        return inputAngleOffset;
    }

    // ---- Goggles ------------------------------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        // Only explain what Create's own lines can't: why the output stopped although the input turns.
        if (inputOverStressed) {
            ModLang.translate("goggles.input_overstressed").style(ChatFormatting.GOLD).forGoggles(tooltip);
            added = true;
        }
        return added;
    }
}
