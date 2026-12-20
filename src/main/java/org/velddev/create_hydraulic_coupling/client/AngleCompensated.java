package org.velddev.create_hydraulic_coupling.client;

/** Implemented on every {@code KineticBlockEntity} by {@code KineticBlockEntityMixin}. See {@link RotationClock}. */
public interface AngleCompensated {

    /** Degrees added to the block's drawn angle to keep it continuous across speed changes. */
    float createHydraulicCoupling$getAngleCompensation();
}
