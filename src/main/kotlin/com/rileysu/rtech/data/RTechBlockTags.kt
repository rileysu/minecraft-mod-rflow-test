package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.MaterialContent
import java.util.concurrent.CompletableFuture
import net.minecraft.core.HolderLookup
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.level.block.Block
import net.neoforged.neoforge.common.data.BlockTagsProvider

/**
 * Makes every machine, cable, ore and storage block mine with a pickaxe, so the drop rule in its loot table applies,
 * and tags each material block by its `c:` tag and by the tool it needs (ADR 0008).
 */
class RTechBlockTags(output: net.minecraft.data.PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
    BlockTagsProvider(output, lookup, RTech.MOD_ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        RTechContent.MACHINES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE, it.block.get()) }
        RTechContent.CABLES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE, it.block.get()) }
        MaterialContent.BLOCK_PIECES.forEach { piece ->
            val blocks = piece.blocks.map { it.get() }.toTypedArray()
            tag(BlockTags.MINEABLE_WITH_PICKAXE, *blocks)
            tag(BlockTags.NEEDS_STONE_TOOL, *blocks)
            tag(RTechBlockTagKeys[piece.material, piece.form], *blocks)
            if (piece.form == Form.STORAGE_BLOCK) tag(BlockTags.BEACON_BASE_BLOCKS, *blocks)
        }
    }

    private fun tag(tag: TagKey<Block>, vararg blocks: Block) {
        val appender = tag(tag)
        blocks.forEach { appender.add(it.builtInRegistryHolder().key()) }
    }
}
