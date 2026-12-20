package org.velddev.create_hydraulic_coupling.datagen;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import org.velddev.create_hydraulic_coupling.Main;

/** Data generation ({@code ./gradlew runData}). Client only: Ponder scenes are client code. */
@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT) // GatherDataEvent is a mod bus event: routed there
public final class CouplerDatagen {

    private CouplerDatagen() {
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeClient(), new PonderLangProvider());
    }
}
