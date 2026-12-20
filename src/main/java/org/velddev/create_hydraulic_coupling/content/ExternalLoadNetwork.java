package org.velddev.create_hydraulic_coupling.content;

/**
 * Implemented on Create's {@code KineticNetwork} by {@code KineticNetworkMixin}. Lets a coupler add stress (SU) to a
 * network it is not a member of: the coupler sits next to the input network but must not join it, or both sides
 * would be forced to the same speed.
 */
public interface ExternalLoadNetwork {

    /** Sets (or clears, with 0) the stress in SU this coupler adds to the network, then recomputes the network. */
    void createHydraulicCoupling$setExternalLoad(HydraulicCouplerBlockEntity coupler, float stress);

    float createHydraulicCoupling$getExternalLoad(HydraulicCouplerBlockEntity coupler);

    float createHydraulicCoupling$getCapacity();

    float createHydraulicCoupling$getStress();
}
