package org.velddev.create_hydraulic_coupling.mixins;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = RotationPropagator.class, remap = false)
public interface RotationPropagatorInvoker {

    @Invoker("getAxisModifier")
    static float invokeGetAxisModifier(KineticBlockEntity be, Direction dir) {
        throw new AssertionError();
    }
}
