package org.velddev.create_hydraulic_coupling.registry;

import net.minecraft.world.item.BlockItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.velddev.create_hydraulic_coupling.Main;

public class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Main.MODID);

    public static final DeferredItem<BlockItem> HYDRAULIC_COUPLER = ITEMS.registerSimpleBlockItem(ModBlocks.HYDRAULIC_COUPLER);

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
