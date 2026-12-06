package com.rileysu.rtech

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Issue #54 datagen (AC3): the Wrench is crafted from 3 Bronze Ingots in a Y with `c:` tag inputs,
 * and datagen writes its recipe, model and `en_us` name into committed `src/generated/resources`
 * (ADR 0005, ADR 0008, ADR 0027).
 */
class WrenchContentTest {

    private val generated: Path = Path(requireNotNull(System.getProperty("rtech.generated")) { "the Gradle test task sets rtech.generated" })

    @Test
    fun `Wrench is crafted from 3 Bronze Ingots in a Y with c tag inputs`() {
        val recipe = recipe("wrench")
        assertEquals("minecraft:crafting_shaped", recipe.get("type").asString)
        assertEquals("rtech:wrench", recipe.getAsJsonObject("result").get("id").asString)
        // 3 Bronze Ingots in a Y: one on top, two on the bottom row
        val key = recipe.getAsJsonObject("key").get("B").asString
        assertEquals("#c:ingots/bronze", key, "Bronze Ingot input via c: tag")
        val pattern = recipe.getAsJsonArray("pattern").map { it.asString }
        assertEquals(listOf("B ", "BB", "B "), pattern, "3 Bronze Ingots in a Y")
    }

    @Test
    fun `datagen writes the Wrench model and en_us name`() {
        assertTrue(resolve("assets/rtech/models/item/wrench.json").readText().isNotEmpty(), "wrench model")
        assertTrue(resolve("assets/rtech/items/wrench.json").readText().isNotEmpty(), "wrench item model")
        val lang = JsonParser.parseString(resolve("assets/rtech/lang/en_us.json").readText()).asJsonObject
        assertEquals("Wrench", lang.get("item.rtech.wrench").asString)
    }

    private fun recipe(id: String): JsonObject =
        JsonParser.parseString(resolve("data/rtech/recipe/$id.json").readText()).asJsonObject

    private fun resolve(relative: String): Path = generated.resolve(relative)
}