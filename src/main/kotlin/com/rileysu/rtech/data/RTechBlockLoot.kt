package com.rileysu.rtech.data

import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.MaterialContent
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

    private val materials: List<Block> = MaterialContent.BLOCK_PIECES.flatMap { piece -> piece.blocks.map { it.get() } }

    override fun getKnownBlocks(): Iterable<Block> = machines + cables + materials

    override fun generate() {
        cables.forEach(::dropSelf)
        MaterialContent.BLOCK_PIECES.forEach { piece ->
            piece.blocks.forEach { block ->
                if (piece.form == Form.ORE_OVERLAY) add(block.get(), createOreDrop(block.get(), MaterialContent[piece.material, Form.RAW].item.get()))
                else dropSelf(block.get())
            }
        }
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
