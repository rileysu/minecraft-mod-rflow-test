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
 * Issue #52 datagen: Steel Casing + Steel Upgrade Kit recipes, models, `en_us` names are written
 * by datagen into committed `src/generated/resources` (ADR 0005, ADR 0027); Steel Ingot tagged
 * `c:ingots/steel` (ADR 0008).
 */
class SteelContentTest {

    private val generated: Path = Path(requireNotNull(System.getProperty("rtech.generated")) { "the Gradle test task sets rtech.generated" })

    // ---- recipes (C1) -----------------------------------------------------------

    @Test
    fun `Steel Casing times 2 is crafted from 8 Steel Ingots in a ring`() {
        val recipe = recipe("steel_casing")
        assertEquals("minecraft:crafting_shaped", recipe.get("type").asString)
        assertEquals("rtech:steel_casing", recipe.getAsJsonObject("result").get("id").asString)
        assertEquals(2, recipe.getAsJsonObject("result").get("count").asInt, "Steel Casing ×2")
        // 8 Steel Ingots in a ring
        val key = recipe.getAsJsonObject("key").get("S").asString
        assertEquals("#c:ingots/steel", key, "Steel Ingot input via c: tag")
        val pattern = recipe.getAsJsonArray("pattern").map { it.asString }
        assertEquals(listOf("SSS", "S S", "SSS"), pattern, "ring of 8 in a 3x3")
    }

    @Test
    fun `Steel Upgrade Kit is crafted from Steel Casing plus 4 Steel Ingots`() {
        val recipe = recipe("steel_upgrade_kit")
        assertEquals("minecraft:crafting_shapeless", recipe.get("type").asString)
        assertEquals("rtech:steel_upgrade_kit", recipe.getAsJsonObject("result").get("id").asString)
        val ingredients = recipe.getAsJsonArray("ingredients").map { it.asString }.sorted()
        assertEquals(listOf("#c:ingots/steel", "#c:ingots/steel", "#c:ingots/steel", "#c:ingots/steel", "rtech:steel_casing").sorted(), ingredients, "Steel Casing + 4 Steel Ingots")
    }

    // ---- models + names (C5/C6) -------------------------------------------------

    @Test
    fun `datagen writes models and en_us names for Steel Casing and Steel Upgrade Kit`() {
        assertTrue(resolve("assets/rtech/models/item/steel_casing.json").readText().contains("steel_casing"), "steel_casing model")
        assertTrue(resolve("assets/rtech/items/steel_casing.json").readText().isNotEmpty(), "steel_casing item model")
        assertTrue(resolve("assets/rtech/models/item/steel_upgrade_kit.json").readText().isNotEmpty(), "steel_upgrade_kit model")
        assertTrue(resolve("assets/rtech/items/steel_upgrade_kit.json").readText().isNotEmpty(), "steel_upgrade_kit item model")
        val lang = JsonParser.parseString(resolve("assets/rtech/lang/en_us.json").readText()).asJsonObject
        assertEquals("Steel Casing", lang.get("item.rtech.steel_casing").asString)
        assertEquals("Steel Upgrade Kit", lang.get("item.rtech.steel_upgrade_kit").asString)
    }

    @Test
    fun `Steel Ingot is registered texture and c ingots steel tag`() {
        assertTrue(resolve("assets/rtech/textures/item/steel_ingot.png").toFile().exists(), "steel_ingot texture")
        val tag = JsonParser.parseString(resolve("data/c/tags/item/ingots/steel.json").readText()).asJsonObject
        assertTrue(tag.getAsJsonArray("values").map { it.asString }.contains("rtech:steel_ingot"), "c:ingots/steel contains rtech:steel_ingot")
    }

    // ---- raised machine naming (C5) --------------------------------------------

    @Test
    fun `raised machines are named Steel and keep tier 2 model`() {
        val lang = JsonParser.parseString(resolve("assets/rtech/lang/en_us.json").readText()).asJsonObject
        assertEquals("Steel Combustion Generator", lang.get("block.rtech.combustion_generator.tier.two").asString)
        assertEquals("Steel Electric Furnace", lang.get("block.rtech.electric_furnace.tier.two").asString)
        // tier-2 model uses steel casing on 5 faces + steel front
        val model = JsonParser.parseString(resolve("assets/rtech/models/block/electric_furnace_two.json").readText()).asJsonObject.getAsJsonObject("textures")
        assertEquals("rtech:block/steel_casing", model.get("up").asString)
        assertEquals("rtech:block/steel_electric_furnace_front", model.get("north").asString)
    }

    private fun recipe(id: String): JsonObject =
        JsonParser.parseString(resolve("data/rtech/recipe/$id.json").readText()).asJsonObject

    private fun resolve(relative: String): Path = generated.resolve(relative)
}
