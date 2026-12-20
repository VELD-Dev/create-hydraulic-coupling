package org.velddev.create_hydraulic_coupling.client.ponder;

import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.registry.ModItems;

public class CouplerPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return Main.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderPlugin.super.registerScenes(helper);
        PonderSceneRegistrationHelper<DeferredHolder<Item, ?>> h = helper.withKeyFunction(DeferredHolder::getId);
        h.forComponents(ModItems.HYDRAULIC_COUPLER)
                .addStoryBoard("hydraulic_coupler/intro", CouplerScenes::intro)
                .addStoryBoard("hydraulic_coupler/overstress", CouplerScenes::overstress)
                .addStoryBoard("hydraulic_coupler/edge_case", CouplerScenes::loopBack);
    }
}
