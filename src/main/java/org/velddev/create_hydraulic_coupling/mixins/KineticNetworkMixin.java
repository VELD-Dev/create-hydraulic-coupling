package org.velddev.create_hydraulic_coupling.mixins;

import com.simibubi.create.content.kinetics.KineticNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.velddev.create_hydraulic_coupling.content.ExternalLoadNetwork;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Adds the loads of couplers driven by this network to its stress total. Loads of couplers that were removed,
 * unloaded or moved to another network are dropped on the next recalculation.
 */
@Mixin(value = KineticNetwork.class, remap = false)
public abstract class KineticNetworkMixin implements ExternalLoadNetwork {

    @Shadow private float currentCapacity;
    @Shadow private float currentStress;

    @Shadow public abstract void updateStress();

    @Unique
    private final Map<HydraulicCouplerBlockEntity, Float> createHydraulicCoupling$loads = new IdentityHashMap<>();

    @Inject(method = "calculateStress", at = @At("RETURN"), cancellable = true)
    private void createHydraulicCoupling$addExternalLoads(CallbackInfoReturnable<Float> cir) {
        if (createHydraulicCoupling$loads.isEmpty())
            return;
        float total = 0;
        for (Iterator<Map.Entry<HydraulicCouplerBlockEntity, Float>> it = createHydraulicCoupling$loads.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<HydraulicCouplerBlockEntity, Float> entry = it.next();
            if (!entry.getKey().isStillLoading((KineticNetwork) (Object) this)) {
                it.remove();
                continue;
            }
            total += entry.getValue();
        }
        cir.setReturnValue(cir.getReturnValueF() + total);
    }

    @Override
    public void createHydraulicCoupling$setExternalLoad(HydraulicCouplerBlockEntity coupler, float stress) {
        Float previous = stress > 0 ? createHydraulicCoupling$loads.put(coupler, stress) : createHydraulicCoupling$loads.remove(coupler);
        if (previous == null ? stress > 0 : previous != stress)
            updateStress();
    }

    @Override
    public float createHydraulicCoupling$getExternalLoad(HydraulicCouplerBlockEntity coupler) {
        return createHydraulicCoupling$loads.getOrDefault(coupler, 0f);
    }

    @Override
    public float createHydraulicCoupling$getCapacity() {
        return currentCapacity;
    }

    @Override
    public float createHydraulicCoupling$getStress() {
        return currentStress;
    }
}
