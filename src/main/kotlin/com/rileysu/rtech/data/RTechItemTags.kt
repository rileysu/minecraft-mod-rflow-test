package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.MaterialContent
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
        MaterialContent.ALL.forEach { tag(RTechTags[it.material, it.form], *it.items.toTypedArray()) }
    }

    private fun tag(tag: TagKey<Item>, vararg items: ItemLike) {
        val appender = tag(tag)
        items.forEach { appender.add(it.asItem().builtInRegistryHolder().key()) }
    }
}
