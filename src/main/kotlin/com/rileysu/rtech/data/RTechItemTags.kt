package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import java.util.concurrent.CompletableFuture
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.data.PackOutput
import net.minecraft.data.tags.TagsProvider
import net.minecraft.world.item.Item

/**
 * Writes the `c:` ingot tags the machine recipes take. Bronze, steel and tin items belong to tier 1 content, so the tags
 * are empty until it lists them, and the recipes still load.
 */
class RTechItemTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
    TagsProvider<Item>(output, Registries.ITEM, lookup, RTech.MOD_ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        listOf(RTechTags.BRONZE_INGOTS, RTechTags.TIN_INGOTS, RTechTags.STEEL_INGOTS).forEach(::getOrCreateRawBuilder)
    }
}
