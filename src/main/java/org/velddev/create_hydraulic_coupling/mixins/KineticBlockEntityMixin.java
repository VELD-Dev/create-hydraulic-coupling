package org.velddev.create_hydraulic_coupling.mixins;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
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
import org.velddev.create_hydraulic_coupling.client.RotationClock;

/**
 * Client side: keeps the drawn angle of every kinetic block continuous when its speed changes, so that blocks driven
 * by a ramping coupler turn smoothly instead of rolling back on each update. See {@link RotationClock}.
 * Common mixin (KineticBlockEntity exists on both sides); the client-only code only runs on client packets.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class KineticBlockEntityMixin {

    @Shadow protected float speed;

    @Unique private float createHydraulicCoupling$speedBeforeRead;
    @Unique private float createHydraulicCoupling$angleCompensation;

    @Inject(method = "read", at = @At("HEAD"))
    private void createHydraulicCoupling$beforeRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        createHydraulicCoupling$speedBeforeRead = speed;
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void createHydraulicCoupling$afterRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        Level level = ((BlockEntity) (Object) this).getLevel();
        if (!clientPacket || level == null || !level.isClientSide)
            return;
        createHydraulicCoupling$angleCompensation = RotationClock.compensate(
                createHydraulicCoupling$angleCompensation, createHydraulicCoupling$speedBeforeRead, speed, level);
    }

    @Inject(method = "getRotationAngleOffset", at = @At("RETURN"), cancellable = true)
    private void createHydraulicCoupling$addCompensation(Direction.Axis axis, CallbackInfoReturnable<Integer> cir) {
        if (createHydraulicCoupling$angleCompensation != 0)
            cir.setReturnValue(cir.getReturnValueI() + Math.round(createHydraulicCoupling$angleCompensation));
    }
}
