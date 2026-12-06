package com.rileysu.rtech

import net.minecraft.core.RegistrySetBuilder
import net.minecraft.core.registries.Registries
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.data.event.GatherDataEvent

/** Registers RTech datagen providers on `runData` (ADR 0005); output committed to `src/generated`. */
class RTechDataGenerator {

    /** Registers RTech datagen providers. */
    @EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
    companion object {

    /** Adds recipe/loot (reloadable registry) + model/blockstate + `en_us` providers. */
    @JvmStatic
    @SubscribeEvent
    fun gatherData(event: GatherDataEvent.Client) {
        val pack = event.defaultPackGenerator
        pack.addProvider(RTechModelProvider(pack.packOutput))
        pack.createProvider { output -> RTechLanguageProvider(output) }
        pack.createReloadableRegistryObjects(
            RegistrySetBuilder().add(RTechRecipeProvider.create()),
            setOf(RTech.MOD_ID),
        )
    }
    }
}
