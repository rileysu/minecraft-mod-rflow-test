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
 * Issue #53 datagen: the Bronze + Steel Battery recipes, models, blockstates, loot tables and
 * `en_us` names are written by datagen into committed `src/generated/resources` (ADR 0005, ADR
 * 0011). The Steel Battery craft-up uses the `rtech:battery_upgrade` serializer (keeps energy).
 */
class BatteryContentTest {

    private val generated: Path = Path(requireNotNull(System.getProperty("rtech.generated")) { "the Gradle test task sets rtech.generated" })

    // ---- recipes (C4/C6) --------------------------------------------------------

    @Test
    fun `Bronze Battery is crafted from Bronze Casing plus 4 Copper Ingots and 4 Tin Ingots`() {
        val recipe = recipe("bronze_battery")
        assertEquals("minecraft:crafting_shapeless", recipe.get("type").asString)
        assertEquals("rtech:bronze_battery", recipe.getAsJsonObject("result").get("id").asString)
        val ingredients = recipe.getAsJsonArray("ingredients").map { it.asString }.sorted()
        assertEquals(
            listOf(
                "#c:ingots/copper", "#c:ingots/copper", "#c:ingots/copper", "#c:ingots/copper",
                "#c:ingots/tin", "#c:ingots/tin", "#c:ingots/tin", "#c:ingots/tin",
                "rtech:bronze_casing",
            ).sorted(),
            ingredients,
            "Bronze Casing + 4 Copper + 4 Tin",
        )
    }

    @Test
    fun `Steel Battery is crafted from a Bronze Battery plus 4 Steel Ingots and 4 Redstone Dust`() {
        val recipe = recipe("steel_battery")
        // the craft-up keeps energy, so it uses the custom serializer
        assertEquals("rtech:battery_upgrade", recipe.get("type").asString)
        assertEquals("rtech:steel_battery", recipe.getAsJsonObject("result").get("id").asString)
        val ingredients = recipe.getAsJsonArray("ingredients").map { it.asString }.sorted()
        assertEquals(
            listOf(
                "rtech:bronze_battery",
                "#c:ingots/steel", "#c:ingots/steel", "#c:ingots/steel", "#c:ingots/steel",
                "minecraft:redstone", "minecraft:redstone", "minecraft:redstone", "minecraft:redstone",
            ).sorted(),
            ingredients,
            "Bronze Battery + 4 Steel + 4 Redstone",
        )
    }

    // ---- models + blockstates + loot (C6) --------------------------------------

    @Test
    fun `datagen writes models, blockstates and loot tables for both Batteries`() {
        for (name in listOf("bronze_battery", "steel_battery")) {
            assertTrue(resolve("assets/rtech/models/block/${name}_${if (name.startsWith("bronze")) "one" else "two"}.json").readText().isNotEmpty(), "$name block model")
            assertTrue(resolve("assets/rtech/items/$name.json").readText().isNotEmpty(), "$name item model")
            assertTrue(resolve("assets/rtech/blockstates/$name.json").readText().isNotEmpty(), "$name blockstate")
            val loot = JsonParser.parseString(resolve("data/rtech/loot_table/blocks/$name.json").readText()).asJsonObject
            val include = loot.getAsJsonArray("pools").get(0).asJsonObject
                .getAsJsonArray("entries").get(0).asJsonObject
                .getAsJsonObject("modifier").getAsJsonArray("include").map { it.asString }
            assertTrue(include.contains("rtech:tier"), "$name loot copies tier")
            assertTrue(include.contains("rtech:energy"), "$name loot copies energy")
        }
        // battery front textures exist
        assertTrue(resolve("assets/rtech/textures/block/bronze_battery_front.png").toFile().exists(), "bronze battery front")
        assertTrue(resolve("assets/rtech/textures/block/steel_battery_front.png").toFile().exists(), "steel battery front")
    }

    // ---- en_us names (C6) ------------------------------------------------------

    @Test
    fun `datagen writes en_us names for both Batteries`() {
        val lang = JsonParser.parseString(resolve("assets/rtech/lang/en_us.json").readText()).asJsonObject
        assertEquals("Bronze Battery", lang.get("block.rtech.battery.tier.one").asString)
        assertEquals("Steel Battery", lang.get("block.rtech.battery.tier.two").asString)
    }

    private fun recipe(id: String): JsonObject =
        JsonParser.parseString(resolve("data/rtech/recipe/$id.json").readText()).asJsonObject

    private fun resolve(relative: String): Path = generated.resolve(relative)
}