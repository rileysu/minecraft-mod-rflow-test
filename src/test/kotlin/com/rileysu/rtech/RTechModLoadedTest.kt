package com.rileysu.rtech

import com.rileysu.rtech.ModMetadata.mods
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.neoforged.fml.ModList

/**
 * NeoForge-loaded layer: runs under the ModDevGradle JUnit harness with the `rtech` mod loaded.
 * Asserts `rtech` is present in [ModList] and that its reported version matches the expanded metadata.
 */
class RTechModLoadedTest {

    @Test
    fun `rtech is loaded in ModList`() {
        assertTrue(ModList.get().isLoaded(RTech.MOD_ID), "expected '${RTech.MOD_ID}' in ModList: ${ModList.get().getSortedMods().map { it.modId }}")
    }

    @Test
    fun `loaded rtech reports the metadata version`() {
        val metadata = ModMetadata.forMod(javaClass.classLoader, RTech.MOD_ID)
        val metadataVersion = metadata.mods().single { it.modId == RTech.MOD_ID }.version

        val container = ModList.get().getModContainerById(RTech.MOD_ID)
            .orElseThrow { AssertionError("expected '${RTech.MOD_ID}' in ModList") }

        assertEquals(metadataVersion, container.modInfo.version.toString())
    }
}
