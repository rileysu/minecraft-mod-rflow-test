package com.rileysu.rtech

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.material.Tier
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.resources.Identifier

/**
 * Datagen blockstates + models + loot tables + item models (ADR 0005, ADR 0014, ADR 0021).
 * Machines: `tier` × `facing` variants; `minecraft:block/cube` with tier casing on 5 faces and
 * tier front on the facing side; per-tier `models/block/<machine>_<tier>`; item `minecraft:select`
 * on `rtech:tier`. Loot: self-drop copying `rtech:tier` + `rtech:energy`, inventory drops separate.
 */
class RTechModelProvider(private val output: PackOutput) : DataProvider {

    override fun run(cache: CachedOutput): CompletableFuture<*> {
        val futures = mutableListOf<CompletableFuture<*>>()
        for (machine in Machine.ALL) futures += generateMachine(cache, machine)
        // Bronze Casing simple item on the bronze casing texture
        val casingTex = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/bronze_casing")
        futures += save(cache, RESOURCE_PACK, "items", id("bronze_casing"), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/bronze_casing")))
        futures += save(cache, RESOURCE_PACK, "models/item", id("bronze_casing"), generatedItem(casingTex))
        // Bronze / Tin / Steel Ingot material items on their generated item textures (c:ingots/* tagged, ADR 0008)
        for (ingot in listOf("bronze_ingot", "tin_ingot", "steel_ingot")) {
            val ingotTex = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/$ingot")
            futures += save(cache, RESOURCE_PACK, "items", id(ingot), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/$ingot")))
            futures += save(cache, RESOURCE_PACK, "models/item", id(ingot), generatedItem(ingotTex))
        }
        // Steel Casing simple item on the steel casing texture (ADR 0027, tier 2)
        val steelCasingTex = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/steel_casing")
        futures += save(cache, RESOURCE_PACK, "items", id("steel_casing"), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/steel_casing")))
        futures += save(cache, RESOURCE_PACK, "models/item", id("steel_casing"), generatedItem(steelCasingTex))
        // Steel Upgrade Kit simple item on the steel casing texture (ADR 0014, Upgrade Kit)
        futures += save(cache, RESOURCE_PACK, "items", id("steel_upgrade_kit"), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/steel_upgrade_kit")))
        futures += save(cache, RESOURCE_PACK, "models/item", id("steel_upgrade_kit"), generatedItem(steelCasingTex))
        // `c:ingots/bronze` + `c:ingots/tin` + `c:ingots/steel` tags feed the casing + kit recipes (ADR 0008)
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/bronze"), tag("${RTech.MOD_ID}:bronze_ingot"))
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/tin"), tag("${RTech.MOD_ID}:tin_ingot"))
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/steel"), tag("${RTech.MOD_ID}:steel_ingot"))
        return CompletableFuture.allOf(*futures.toTypedArray())
    }

    override fun getName(): String = "RTech machine models + loot"

    private fun generateMachine(cache: CachedOutput, machine: Machine): List<CompletableFuture<*>> {
        val futures = mutableListOf<CompletableFuture<*>>()
        val blockId = id(machine.id)
        val casingTierFront = mutableListOf<Pair<Tier, String>>()

        // per-tier models
        for (tier in Tier.entries.filter { it in machine.tiers }) {
            val modelName = "${machine.id}_${tier.key}"
            val casing = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.signature.id}_casing")
            val front = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.signature.id}_${machine.id}_front")
            futures += save(cache, RESOURCE_PACK, "models/block", id(modelName), machineModel(casing, front))
            // per-tier item model sharing the block model
            futures += save(cache, RESOURCE_PACK, "models/item", id(modelName), modelParent(id("block/$modelName")))
            casingTierFront += tier to modelName
        }

        // blockstate: variants keyed `tier=...,facing=...`, front rotates with `facing`
        val variants = JsonObject()
        for ((tier, modelName) in casingTierFront) {
            for (facing in FACINGS) {
                val key = "tier=${tier.key},facing=${facing.first}"
                val variant = JsonObject().apply {
                    addProperty("model", id("block/$modelName").toString())
                    if (facing.second != 0) addProperty("y", facing.second)
                }
                variants.add(key, variant)
            }
        }
        futures += save(cache, RESOURCE_PACK, "blockstates", blockId, JsonObject().apply { add("variants", variants) })

        // item model `minecraft:select` on `rtech:tier`
        futures += save(cache, RESOURCE_PACK, "items", blockId, selectTierItem(machine, casingTierFront.map { it.second }))

        // loot table: self-drop + copy `rtech:tier` + `rtech:energy`
        futures += save(cache, DATA_PACK, "loot_table/blocks", blockId, lootTable(machine.id))

        return futures
    }

    // ---- json builders ----------------------------------------------------------

    private fun machineModel(casing: Identifier, front: Identifier): JsonObject = JsonObject().apply {
        addProperty("parent", "minecraft:block/cube")
        add("textures", JsonObject().apply {
            addProperty("particle", casing.toString())
            addProperty("down", casing.toString())
            addProperty("up", casing.toString())
            addProperty("north", front.toString())
            addProperty("east", casing.toString())
            addProperty("south", casing.toString())
            addProperty("west", casing.toString())
        })
    }

    private fun modelParent(parent: Identifier): JsonObject = JsonObject().apply { addProperty("parent", parent.toString()) }

    private fun modelItem(model: Identifier): JsonObject = JsonObject().apply {
        add("model", JsonObject().apply { addProperty("type", "minecraft:model"); addProperty("model", model.toString()) })
    }

    private fun tag(value: String): JsonObject = JsonObject().apply { add("values", JsonArray().apply { add(value) }) }

    private fun generatedItem(texture: Identifier): JsonObject = JsonObject().apply {
        addProperty("parent", "minecraft:item/generated")
        add("textures", JsonObject().apply { addProperty("layer0", texture.toString()) })
    }

    private fun selectTierItem(machine: Machine, modelNames: List<String>): JsonObject {
        // modelNames align with `Tier.entries.filter{...}` order; re-derive per case
        val tiers = Tier.entries.filter { it in machine.tiers }
        val cases = JsonArray()
        tiers.forEachIndexed { index, tier ->
            val caseObj = JsonObject().apply {
                add("when", JsonArray().apply { add(tier.key) })
                add("model", JsonObject().apply { addProperty("type", "minecraft:model"); addProperty("model", id("item/${modelNames[index]}").toString()) })
            }
            cases.add(caseObj)
        }
        return JsonObject().apply {
            addProperty("type", "minecraft:select")
            addProperty("property", "minecraft:component")
            addProperty("component", "${RTech.MOD_ID}:tier")
            add("cases", cases)
            add("fallback", JsonObject().apply { addProperty("type", "minecraft:model"); addProperty("model", id("item/${modelNames.first()}").toString()) })
        }
    }

    private fun lootTable(blockName: String): JsonObject = JsonObject().apply {
        addProperty("type", "minecraft:block")
        addProperty("random_sequence", id("blocks/$blockName").toString())
        add("pools", JsonArray().apply {
            add(JsonObject().apply {
                add("condition", JsonObject().apply { addProperty("type", "minecraft:survives_explosion") })
                addProperty("rolls", 1)
                add("entries", JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("type", "minecraft:item")
                        addProperty("name", id(blockName).toString())
                        add("modifier", JsonObject().apply {
                            addProperty("type", "minecraft:copy_components")
                            addProperty("source", "block_entity")
                            add("include", JsonArray().apply { add("${RTech.MOD_ID}:tier"); add("${RTech.MOD_ID}:energy") })
                        })
                    })
                })
            })
        })
    }

    // ---- output -----------------------------------------------------------------

    private fun save(cache: CachedOutput, target: PackOutput.Target, kind: String, id: Identifier, json: JsonObject): CompletableFuture<*> {
        val provider = output.createPathProvider(target, kind)
        return DataProvider.saveStable(cache, json, provider.json(id))
    }

    private fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(RTech.MOD_ID, path)

    companion object {
        private val RESOURCE_PACK = PackOutput.Target.RESOURCE_PACK
        private val DATA_PACK = PackOutput.Target.DATA_PACK

        /** `facing` serialized name -> `y` rotation degrees, for blockstate variants. */
        private val FACINGS = listOf("north" to 0, "east" to 90, "south" to 180, "west" to 270)
    }
}
