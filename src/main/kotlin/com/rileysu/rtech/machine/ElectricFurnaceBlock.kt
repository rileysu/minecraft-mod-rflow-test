package com.rileysu.rtech.machine

import java.util.function.Supplier
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour

/** The tier-1 Electric Furnace block; runs vanilla `smelting` on FE (ADR 0014, ADR 0026). */
class ElectricFurnaceBlock(
    properties: BlockBehaviour.Properties,
    blockEntityType: Supplier<BlockEntityType<out MachineBlockEntity>>,
) : MachineBlock(properties, Machine.ELECTRIC_FURNACE, blockEntityType)
