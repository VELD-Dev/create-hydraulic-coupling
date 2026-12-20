package org.velddev.create_hydraulic_coupling.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

/**
 * When two sources turning in opposite directions meet, Create destroys the block where they meet. If one of the
 * two networks is driven by a coupler, the coupler lets go instead (see {@link HydraulicCouplerBlockEntity#decouple}):
 * its output is then free to be driven the other way.
 */
@Mixin(value = RotationPropagator.class, remap = false)
public abstract class RotationPropagatorMixin {

    /** Ordinal 1: the "opposite directions" branch of propagateNewSource (0 is "too fast", 2 is "cycle"). */
    @WrapOperation(method = "propagateNewSource",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z", ordinal = 1))
    private static boolean createHydraulicCoupling$decoupleInsteadOfBreaking(Level level, BlockPos pos, boolean drop,
                                                                             Operation<Boolean> original,
                                                                             @Local(argsOnly = true) KineticBlockEntity current,
                                                                             @Local(ordinal = 1) KineticBlockEntity neighbour) {
        // A coupler releasing its network still reports its old speed: that clash is expected, see release().
        if (neighbour instanceof HydraulicCouplerBlockEntity c && c.isReleasing()
                || current instanceof HydraulicCouplerBlockEntity c2 && c2.isReleasing())
            return false;
        // The side that is not driven by the coupler is the one that takes the output over.
        HydraulicCouplerBlockEntity coupler = HydraulicCouplerBlockEntity.couplerDriving(neighbour);
        KineticBlockEntity opposing = current;
        if (coupler == null) {
            coupler = HydraulicCouplerBlockEntity.couplerDriving(current);
            opposing = neighbour;
        }
        if (coupler == null)
            return original.call(level, pos, drop);
        coupler.decouple(opposing.getBlockPos());
        return false;
    }
}
