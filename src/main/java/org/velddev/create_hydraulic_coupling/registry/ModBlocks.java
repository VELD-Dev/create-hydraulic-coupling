package org.velddev.create_hydraulic_coupling.registry;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlock;

public class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Main.MODID);

    public static final DeferredBlock<HydraulicCouplerBlock> HYDRAULIC_COUPLER = BLOCKS.registerBlock(
            "hydraulic_coupler",
            HydraulicCouplerBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.COPPER)
                    .strength(1.5f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
    );

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }

}
