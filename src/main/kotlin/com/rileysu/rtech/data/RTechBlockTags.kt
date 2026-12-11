package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechContent
import java.util.concurrent.CompletableFuture
import net.minecraft.core.HolderLookup
import net.minecraft.data.PackOutput
import net.minecraft.tags.BlockTags
import net.neoforged.neoforge.common.data.BlockTagsProvider

/** Makes every machine mine with a pickaxe, so the drop rule in its loot table applies. */
class RTechBlockTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
    BlockTagsProvider(output, lookup, RTech.MOD_ID) {

    override fun addTags(registries: HolderLookup.Provider) {
        RTechContent.MACHINES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE).add(it.block.get().builtInRegistryHolder().key()) }
        RTechContent.CABLES.forEach { tag(BlockTags.MINEABLE_WITH_PICKAXE).add(it.block.get().builtInRegistryHolder().key()) }
    }
}
