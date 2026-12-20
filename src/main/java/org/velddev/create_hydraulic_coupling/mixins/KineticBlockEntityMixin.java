package org.velddev.create_hydraulic_coupling.mixins;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.velddev.create_hydraulic_coupling.client.AngleCompensated;
import org.velddev.create_hydraulic_coupling.client.RotationClock;

/**
 * Client side: keeps the drawn angle of every kinetic block continuous when its speed changes, so that blocks driven
 * by a ramping coupler turn smoothly instead of rolling back on each update. See {@link RotationClock}.
 * Common mixin (KineticBlockEntity exists on both sides); the client-only code only runs in client levels.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class KineticBlockEntityMixin implements AngleCompensated {

    @Shadow protected float speed;
    @Shadow public BlockPos source;

    @Unique private float createHydraulicCoupling$speedBeforeRead;
    @Unique private float createHydraulicCoupling$angleCompensation;

    @Inject(method = "read", at = @At("HEAD"))
    private void createHydraulicCoupling$beforeRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        createHydraulicCoupling$speedBeforeRead = speed;
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void createHydraulicCoupling$afterRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        Level level = ((BlockEntity) (Object) this).getLevel();
        // Any client-side read: server updates, and Ponder scenes (which reload data with clientPacket = false).
        if (level == null || !level.isClientSide)
            return;
        float from = createHydraulicCoupling$speedBeforeRead;
        if (from == 0 && speed != 0) {
            // Starting to turn (e.g. a block just added to a network that already ramped): take the driving block's
            // correction, scaled by the speed ratio, so the new block lines up with it instead of starting from 0.
            createHydraulicCoupling$angleCompensation = createHydraulicCoupling$fromSource(level);
            return;
        }
        createHydraulicCoupling$angleCompensation = RotationClock.compensate(
                createHydraulicCoupling$angleCompensation, from, speed, level);
    }

    @Unique
    private float createHydraulicCoupling$fromSource(Level level) {
        if (source == null || !(level.getBlockEntity(source) instanceof KineticBlockEntity driver))
            return createHydraulicCoupling$angleCompensation;
        float driverSpeed = driver.getSpeed();
        if (driverSpeed == 0)
            return createHydraulicCoupling$angleCompensation;
        float driverCompensation = ((AngleCompensated) driver).createHydraulicCoupling$getAngleCompensation();
        return (driverCompensation * (speed / driverSpeed)) % 360f;
    }

    @Override
    public float createHydraulicCoupling$getAngleCompensation() {
        return createHydraulicCoupling$angleCompensation;
    }

    @Inject(method = "getRotationAngleOffset", at = @At("RETURN"), cancellable = true)
    private void createHydraulicCoupling$addCompensation(Direction.Axis axis, CallbackInfoReturnable<Integer> cir) {
        if (createHydraulicCoupling$angleCompensation != 0)
            cir.setReturnValue(cir.getReturnValueI() + Math.round(createHydraulicCoupling$angleCompensation));
    }
}
