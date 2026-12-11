package com.rileysu.rtech

import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.common.Mod

/** RTech mod entry point. KotlinForForge instantiates this Kotlin `object`. */
@Mod(RTech.MOD_ID)
object RTech {
    /** The single source of the mod id; metadata and runs read `rtech`. */
    const val MOD_ID = "rtech"

    init {
        RTechContent.register(requireNotNull(ModLoadingContext.get().activeContainer.eventBus) { "the mod has an event bus" })
    }
}
