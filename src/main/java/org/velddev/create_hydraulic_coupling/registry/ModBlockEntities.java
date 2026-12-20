package org.velddev.create_hydraulic_coupling.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.velddev.create_hydraulic_coupling.Main;
import org.velddev.create_hydraulic_coupling.content.HydraulicCouplerBlockEntity;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Main.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HydraulicCouplerBlockEntity>> HYDRAULIC_COUPLER =
            BLOCK_ENTITIES.register("hydraulic_coupler", () -> BlockEntityType.Builder.of(
                    ModBlockEntities::hydraulicCouplerFactory,
                    ModBlocks.HYDRAULIC_COUPLER.get()
            ).build(null));

    private static HydraulicCouplerBlockEntity hydraulicCouplerFactory(BlockPos pos, BlockState state) {
        return new HydraulicCouplerBlockEntity(ModBlockEntities.HYDRAULIC_COUPLER.get(), pos, state);
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }
}
