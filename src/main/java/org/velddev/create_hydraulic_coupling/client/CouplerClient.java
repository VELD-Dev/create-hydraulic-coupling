package org.velddev.create_hydraulic_coupling.client;

import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.ponder.foundation.PonderIndex;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.client.ponder.CouplerPonderPlugin;
import org.velddev.create_hydraulic_coupling.registry.ModBlockEntities;

@EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT)
public final class CouplerClient {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> SimpleBlockEntityVisualizer.builder(ModBlockEntities.HYDRAULIC_COUPLER.get())
                .factory(CouplerVisual::new)
                .skipVanillaRender(be -> true)
                .apply());

        PonderIndex.addPlugin(new CouplerPonderPlugin());
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.HYDRAULIC_COUPLER.get(), CouplerRenderer::new);
    }

    private CouplerClient() {}
}
