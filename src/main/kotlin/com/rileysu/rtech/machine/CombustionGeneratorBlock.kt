package com.rileysu.rtech.machine

import java.util.function.Supplier
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour

/** The tier-1 Combustion Generator block; burns furnace fuel into FE (ADR 0011). */
class CombustionGeneratorBlock(
    properties: BlockBehaviour.Properties,
    blockEntityType: Supplier<BlockEntityType<out MachineBlockEntity>>,
) : MachineBlock(properties, Machine.COMBUSTION_GENERATOR, blockEntityType)
