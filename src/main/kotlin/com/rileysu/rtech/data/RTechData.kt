package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import net.minecraft.data.loot.LootTableProvider
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.data.event.GatherDataEvent
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent

/** Registers RTech's datagen providers; the `data` run writes their output into `src/generated/resources` (ADR 0005). */
@EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
object RTechData {

    /** Recipes and loot tables are datapack registry entries, gathered for this mod only. */
    @SubscribeEvent
    fun gatherRegistries(event: GatherDataRegistryEntriesEvent) {
        event.gatherFor(RTech.MOD_ID)
            .recipe(::RTechRecipes)
            .lootTable(LootTableProvider.SubProviderEntry(::RTechBlockLoot, LootContextParamSets.BLOCK))
    }

    /** Models, language and tags are written in the client data run together with the textures. */
    @SubscribeEvent
    fun gatherData(event: GatherDataEvent.Client) {
        event.createProvider(::RTechModels)
        event.createProvider(::RTechLanguage)
        event.createProvider { output, lookup -> RTechBlockTags(output, lookup) }
        event.createProvider { output, lookup -> RTechItemTags(output, lookup) }
    }
}
