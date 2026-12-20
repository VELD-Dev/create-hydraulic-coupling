package org.velddev.create_hydraulic_coupling;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllCreativeModeTabs;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.velddev.create_hydraulic_coupling.registry.ModBlockEntities;
import org.velddev.create_hydraulic_coupling.registry.ModBlocks;
import org.velddev.create_hydraulic_coupling.registry.ModItems;

@Mod(Main.MODID)
public class Main {
    public static final String MODID = "create_hydraulic_coupling";

    public Main(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreative);

        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SPEC);

        // Partial models must be declared before models are loaded.
        if (FMLEnvironment.dist == Dist.CLIENT)
            org.velddev.create_hydraulic_coupling.client.CouplerPartials.init();
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // Create-style item tooltip (summary + hold [Shift] for details), read from the lang file.
        event.enqueueWork(() -> TooltipModifier.REGISTRY.register(ModItems.HYDRAULIC_COUPLER.get(),
                new ItemDescription.Modifier(ModItems.HYDRAULIC_COUPLER.get(), FontHelper.Palette.STANDARD_CREATE)));
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if(!event.getTabKey().equals(AllCreativeModeTabs.BASE_CREATIVE_TAB.getKey())) return;

        event.insertAfter(
                AllBlocks.ADJUSTABLE_CHAIN_GEARSHIFT.asStack(),
                new ItemStack(ModItems.HYDRAULIC_COUPLER.get()),
                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
        );
    }
}
