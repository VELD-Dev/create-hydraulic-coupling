package org.velddev.create_hydraulic_coupling.mixins.client;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Flywheel's shaders use this counter as their clock. */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {

    @Accessor("ticks")
    int createHydraulicCoupling$getTicks();
}
