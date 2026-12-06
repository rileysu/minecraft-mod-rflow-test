package com.rileysu.rtech

import com.rileysu.rtech.ModMetadata.dependenciesFor
import com.rileysu.rtech.ModMetadata.mods
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pure layer: the expanded `META-INF/neoforge.mods.toml` on the test classpath agrees with the
 * code and the pinned NeoForge/Minecraft targets. Reads only the classpath; the loader is not started.
 */
class RTechModMetadataTest {

    private val metadata = ModMetadata.forMod(javaClass.classLoader, RTech.MOD_ID)

    @Test
    fun `uses the KotlinForForge loader`() {
        assertEquals("kotlinforforge", metadata.get<String>("modLoader"))
    }

    @Test
    fun `loader range covers KotlinForForge 6_0 and later`() {
        assertEquals("[6.0,)", metadata.get<String>("loaderVersion"))
    }

    @Test
    fun `mod id matches the mod entry point constant`() {
        val mod = metadata.mods().singleOrNull { it.modId == RTech.MOD_ID }
        assertNotNull(mod, "expected a [[mods]] entry with modId '${RTech.MOD_ID}', got ${metadata.mods()}")
        assertEquals(RTech.MOD_ID, mod.modId)
    }

    @Test
    fun `requires the pinned neoforge range`() {
        val dependency = metadata.dependenciesFor(RTech.MOD_ID).singleOrNull { it.get<String>("modId") == NEOFORGE_MOD_ID }
        assertNotNull(dependency, "expected a [[dependencies.${RTech.MOD_ID}]] entry for '$NEOFORGE_MOD_ID'")
        assertEquals(NEOFORGE_VERSION_RANGE, dependency.get<String>("versionRange"))
        assertEquals("required", dependency.get<String>("type"))
    }

    @Test
    fun `requires the pinned minecraft range`() {
        val dependency = metadata.dependenciesFor(RTech.MOD_ID).singleOrNull { it.get<String>("modId") == MINECRAFT_MOD_ID }
        assertNotNull(dependency, "expected a [[dependencies.${RTech.MOD_ID}]] entry for '$MINECRAFT_MOD_ID'")
        assertEquals(MINECRAFT_VERSION_RANGE, dependency.get<String>("versionRange"))
        assertEquals("required", dependency.get<String>("type"))
    }

    @Test
    fun `mod id in dependencies matches the mod id`() {
        val dependencyKeys = metadata.get<com.electronwill.nightconfig.core.UnmodifiableConfig>("dependencies")?.entrySet()?.map { it.key }.orEmpty()
        assertTrue(RTech.MOD_ID in dependencyKeys, "expected dependencies keyed by '${RTech.MOD_ID}', got $dependencyKeys")
    }
}
