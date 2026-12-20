package org.velddev.create_hydraulic_coupling.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;
import org.velddev.create_hydraulic_coupling.Main;

/**
 * Rotating parts of the coupler, authored with the output (brass) towards NORTH and the input (copper) towards SOUTH.
 * Create's helpers orient a partial by its SOUTH side, so the parts are turned towards the <b>input</b> side.
 */
public final class CouplerPartials {

    public static final PartialModel INPUT_ROTOR = block("hydraulic_coupler/input_rotor");
    public static final PartialModel OUTPUT_ROTOR = block("hydraulic_coupler/output_rotor");

    private static PartialModel block(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(Main.MODID, "block/" + path));
    }

    /** Loads this class before models are baked (called from the mod constructor, client only). */
    public static void init() {}

    private CouplerPartials() {}
}
