package com.rileysu.rtech.data

import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.data.loot.LootTableSubProvider
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders

/**
 * Each machine drops itself with the tier and energy its block entity holds in data components (ADR 0014).
 * Its inventory is dropped by the block entity, like a furnace's.
 */
class RTechBlockLoot(context: LootTableSubProvider.Context) :
    BlockLootSubProvider(emptySet(), FeatureFlags.REGISTRY.allFlags(), context) {

    private val machines: List<Block> = RTechContent.MACHINES.map { it.block.get() }

    private val cables: List<Block> = RTechContent.CABLES.map { it.block.get() }

    private val plain: List<Block> = RTechContent.PLAIN_BLOCKS.map { it.get() }

    override fun getKnownBlocks(): Iterable<Block> = machines + cables + plain

    override fun generate() {
        cables.forEach(::dropSelf)
        listOf(RTechContent.TIN_ORE, RTechContent.DEEPSLATE_TIN_ORE).forEach { add(it.get(), createOreDrop(it.get(), RTechContent.RAW_TIN.get())) }
        dropSelf(RTechContent.TIN_BLOCK.get())
        dropSelf(RTechContent.BRONZE_BLOCK.get())
        dropSelf(RTechContent.RAW_TIN_BLOCK.get())
        machines.forEach { block ->
            add(
                block,
                LootTable.lootTable().withPool(
                    applyExplosionCondition(
                        block,
                        LootPool.lootPool()
                            .setRolls(ContextIntProviders.exactly(1))
                            .add(
                                LootItem.lootTableItem(block).apply(
                                    CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(RTechComponents.TIER.get())
                                        .include(RTechComponents.ENERGY.get()),
                                ),
                            ),
                    ),
                ),
            )
        }
    }
}
