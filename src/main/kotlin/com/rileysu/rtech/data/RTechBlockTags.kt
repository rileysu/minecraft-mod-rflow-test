package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import java.util.concurrent.CompletableFuture
import net.minecraft.core.HolderLookup
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.level.block.Block
import net.neoforged.neoforge.common.data.BlockTagsProvider

/**
 * Makes every machine, cable, ore and storage block mine with a pickaxe, so the drop rule in its loot table applies,
 * and tags tin by the `c:` tags and by the tool it needs (ADR 0008).
 */
class RTechBlockTags(output: net.minecraft.data.PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
    BlockTagsProvider(output, lookup, RTech.MOD_ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        RTechContent.MACHINES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE, it.block.get()) }
        RTechContent.CABLES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE, it.block.get()) }
        RTechContent.PLAIN_BLOCKS.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE, it.get()) }

        val ores = arrayOf(RTechContent.TIN_ORE.get(), RTechContent.DEEPSLATE_TIN_ORE.get())
        tag(RTechBlockTagKeys.TIN_ORES, *ores)
        tag(BlockTags.NEEDS_STONE_TOOL, *ores, RTechContent.TIN_BLOCK.get(), RTechContent.RAW_TIN_BLOCK.get())
        tag(RTechBlockTagKeys.TIN_BLOCKS, RTechContent.TIN_BLOCK.get())
        tag(RTechBlockTagKeys.RAW_TIN_BLOCKS, RTechContent.RAW_TIN_BLOCK.get())
        tag(BlockTags.BEACON_BASE_BLOCKS, RTechContent.TIN_BLOCK.get(), RTechContent.BRONZE_BLOCK.get())
        tag(BlockTags.NEEDS_STONE_TOOL, RTechContent.BRONZE_BLOCK.get())
        tag(RTechBlockTagKeys.BRONZE_BLOCKS, RTechContent.BRONZE_BLOCK.get())
    }

    private fun tag(tag: TagKey<Block>, vararg blocks: Block) {
        val appender = tag(tag)
        blocks.forEach { appender.add(it.builtInRegistryHolder().key()) }
    }
}
