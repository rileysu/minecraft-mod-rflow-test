package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import java.util.concurrent.CompletableFuture
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.data.PackOutput
import net.minecraft.data.tags.TagsProvider
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Item
import net.minecraft.world.level.ItemLike

/**
 * Writes the `c:` tags RTech's items carry and its recipes take (ADR 0008). Steel ingots belong to tier 2 content,
 * so their tag is empty until it lists them, and the recipes still load.
 */
class RTechItemTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
    TagsProvider<Item>(output, Registries.ITEM, lookup, RTech.MOD_ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        getOrCreateRawBuilder(RTechTags.STEEL_INGOTS)
        tag(RTechTags.BRONZE_INGOTS, RTechContent.BRONZE_INGOT.get())
        tag(RTechTags.BRONZE_NUGGETS, RTechContent.BRONZE_NUGGET.get())
        tag(RTechTags.BRONZE_BLOCKS, RTechContent.BRONZE_BLOCK.asItem())
        tag(RTechTags.TIN_ORES, RTechContent.TIN_ORE.asItem(), RTechContent.DEEPSLATE_TIN_ORE.asItem())
        tag(RTechTags.RAW_TIN, RTechContent.RAW_TIN.get())
        tag(RTechTags.TIN_INGOTS, RTechContent.TIN_INGOT.get())
        tag(RTechTags.TIN_NUGGETS, RTechContent.TIN_NUGGET.get())
        tag(RTechTags.TIN_BLOCKS, RTechContent.TIN_BLOCK.asItem())
        tag(RTechTags.IRON_DUST, RTechContent.IRON_DUST.get())
        tag(RTechTags.COPPER_DUST, RTechContent.COPPER_DUST.get())
        tag(RTechTags.GOLD_DUST, RTechContent.GOLD_DUST.get())
        tag(RTechTags.TIN_DUST, RTechContent.TIN_DUST.get())
        tag(RTechTags.RAW_TIN_BLOCKS, RTechContent.RAW_TIN_BLOCK.asItem())
    }

    private fun tag(tag: TagKey<Item>, vararg items: ItemLike) {
        val appender = tag(tag)
        items.forEach { appender.add(it.asItem().builtInRegistryHolder().key()) }
    }
}
