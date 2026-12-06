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
        // Bronze + Steel Battery: tier blockstate + model + item + self-drop loot keeping energy (ADR 0011)
        futures += generateBattery(cache, "bronze_battery", com.rileysu.rtech.material.Tier.ONE)
        futures += generateBattery(cache, "steel_battery", com.rileysu.rtech.material.Tier.TWO)
        // the charge-slot test item: a simple generated item on the steel ingot texture
        val testTex = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/steel_ingot")
        futures += save(cache, RESOURCE_PACK, "items", id("test_energy"), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/test_energy")))
        futures += save(cache, RESOURCE_PACK, "models/item", id("test_energy"), generatedItem(testTex))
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
        // Wrench simple item (spec #48); reuses the vanilla shears texture as a tool stand-in until it gets its own art
        futures += save(cache, RESOURCE_PACK, "items", id("wrench"), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/wrench")))
        futures += save(cache, RESOURCE_PACK, "models/item", id("wrench"), generatedItem(Identifier.withDefaultNamespace("item/shears")))
        // `c:ingots/bronze` + `c:ingots/tin` + `c:ingots/steel` tags feed the casing + machine + cable recipes (ADR 0008)
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/bronze"), tag("${RTech.MOD_ID}:bronze_ingot"))
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/tin"), tag("${RTech.MOD_ID}:tin_ingot"))
        futures += save(cache, DATA_PACK, "tags/item", Identifier.fromNamespaceAndPath("c", "ingots/steel"), tag("${RTech.MOD_ID}:steel_ingot"))
        // Bronze + Steel Cable: multipart centre + arm per connected face, tier cable texture (ADR 0028)
        for (tier in com.rileysu.rtech.cable.CableTier.entries) futures += generateCable(cache, tier)
        // Steel Battery craft-up: Bronze Battery + 4 Steel Ingots + 4 Redstone Dust, keeping energy
        // (custom `rtech:battery_upgrade` serializer, ADR 0011)
        futures += save(cache, DATA_PACK, "recipe", id("steel_battery"), steelBatteryRecipe())
        return CompletableFuture.allOf(*futures.toTypedArray())
    }

    /** The Steel Battery craft-up recipe JSON (shapeless, `rtech:battery_upgrade` serializer). */
    private fun steelBatteryRecipe(): JsonObject = JsonObject().apply {
        addProperty("type", "${RTech.MOD_ID}:battery_upgrade")
        addProperty("category", "redstone")
        add("ingredients", JsonArray().apply {
            add("${RTech.MOD_ID}:bronze_battery")
            add("#c:ingots/steel")
            add("#c:ingots/steel")
            add("#c:ingots/steel")
            add("#c:ingots/steel")
            add("minecraft:redstone")
            add("minecraft:redstone")
            add("minecraft:redstone")
            add("minecraft:redstone")
        })
        add("result", JsonObject().apply { addProperty("id", "${RTech.MOD_ID}:steel_battery") })
    }

    override fun getName(): String = "RTech machine models + loot"

    // ---- cables (ADR 0028) ------------------------------------------------------

    /**
     * One cable tier: a multipart blockstate (centre always, an arm per connected face), a centre
     * model and an arm model in the tier's `block/<id>` cable texture, an item model on the centre,
     * and a self-drop loot table. Connected = `cable` or `endpoint`; `none`/`disabled` show no arm.
     */
    private fun generateCable(cache: CachedOutput, tier: com.rileysu.rtech.cable.CableTier): List<CompletableFuture<*>> {
        val futures = mutableListOf<CompletableFuture<*>>()
        val texture = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.texture}")
        val centre = id("block/${tier.id}")
        val arm = id("block/${tier.id}_arm")

        // centre: a small cube at the block centre in the cable texture
        futures += save(cache, RESOURCE_PACK, "models/block", id(tier.id), cableElement(listOf(6, 6, 6, 10, 10, 10), texture))
        // arm: a bar from the centre to the north edge; rotated per face by the blockstate
        futures += save(cache, RESOURCE_PACK, "models/block", id("${tier.id}_arm"), cableElement(listOf(6, 6, 0, 10, 10, 8), texture))
        // item model shows the centre
        futures += save(cache, RESOURCE_PACK, "models/item", id(tier.id), modelParent(centre))
        futures += save(cache, RESOURCE_PACK, "items", id(tier.id), modelItem(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "item/${tier.id}")))

        // multipart blockstate: centre + one arm per connected face
        val multipart = JsonArray()
        multipart.add(JsonObject().apply { add("apply", modelApply(centre)) })
        for (face in CABLE_FACES) {
            val apply = modelApply(arm).apply {
                face.second.forEach { (axis, degrees) -> addProperty(axis, degrees) }
            }
            multipart.add(JsonObject().apply {
                add("when", JsonObject().apply { add(face.first, JsonArray().apply { add("cable"); add("endpoint") }) })
                add("apply", apply)
            })
        }
        futures += save(cache, RESOURCE_PACK, "blockstates", id(tier.id), JsonObject().apply { add("multipart", multipart) })

        // loot: self-drop (no block entity, so no component copy)
        futures += save(cache, DATA_PACK, "loot_table/blocks", id(tier.id), cableLootTable(tier.id))
        return futures
    }

    /** A cable's loot table: drops itself, survives an explosion. */
    private fun cableLootTable(blockName: String): JsonObject = JsonObject().apply {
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
                    })
                })
            })
        })
    }

    /** A one-element model with [from]/[to] box and every face on [texture]. */
    private fun cableElement(box: List<Int>, texture: Identifier): JsonObject = JsonObject().apply {
        add("textures", JsonObject().apply { addProperty("0", texture.toString()); addProperty("particle", texture.toString()) })
        add("elements", JsonArray().apply {
            add(JsonObject().apply {
                add("from", JsonArray().apply { box.take(3).forEach { add(it) } })
                add("to", JsonArray().apply { box.drop(3).forEach { add(it) } })
                add("faces", JsonObject().apply {
                    for (face in listOf("north", "south", "east", "west", "up", "down")) {
                        add(face, JsonObject().apply { addProperty("texture", "#0") })
                    }
                })
            })
        })
    }

    private fun modelApply(model: Identifier): JsonObject = JsonObject().apply { addProperty("model", model.toString()) }

    /**
     * One Battery tier (ADR 0011, ADR 0014): a `tier` × `facing` blockstate with the tier's casing
     * on 5 faces and the tier's Battery front on the facing side; a per-tier model; an item model;
     * and a self-drop loot table copying `rtech:tier` + `rtech:energy` (keeps charge on break).
     */
    private fun generateBattery(cache: CachedOutput, blockName: String, tier: Tier): List<CompletableFuture<*>> {
        val futures = mutableListOf<CompletableFuture<*>>()
        val blockId = id(blockName)
        val modelName = "${blockName}_${tier.key}"
        val casing = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.signature.id}_casing")
        val front = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.signature.id}_battery_front")

        // per-tier block model: tier casing on 5 faces + battery front on the facing side
        futures += save(cache, RESOURCE_PACK, "models/block", id(modelName), machineModel(casing, front))
        // per-tier item model sharing the block model
        futures += save(cache, RESOURCE_PACK, "models/item", id(modelName), modelParent(id("block/$modelName")))

        // blockstate: variants keyed `tier=...,facing=...`, front rotates with `facing`
        val variants = JsonObject()
        for (facing in FACINGS) {
            val variant = JsonObject().apply {
                addProperty("model", id("block/$modelName").toString())
                if (facing.second != 0) addProperty("y", facing.second)
            }
            variants.add("tier=${tier.key},facing=${facing.first}", variant)
        }
        futures += save(cache, RESOURCE_PACK, "blockstates", blockId, JsonObject().apply { add("variants", variants) })

        // item model `minecraft:select` on `rtech:tier` (single tier -> one case + fallback)
        val itemModel = JsonObject().apply {
            addProperty("type", "minecraft:select")
            addProperty("property", "minecraft:component")
            addProperty("component", "${RTech.MOD_ID}:tier")
            add("cases", JsonArray().apply {
                add(JsonObject().apply {
                    add("when", JsonArray().apply { add(tier.key) })
                    add("model", JsonObject().apply { addProperty("type", "minecraft:model"); addProperty("model", id("item/$modelName").toString()) })
                })
            })
            add("fallback", JsonObject().apply { addProperty("type", "minecraft:model"); addProperty("model", id("item/$modelName").toString()) })
        }
        futures += save(cache, RESOURCE_PACK, "items", blockId, itemModel)

        // loot: self-drop + copy `rtech:tier` + `rtech:energy` (keeps stored charge)
        futures += save(cache, DATA_PACK, "loot_table/blocks", blockId, lootTable(blockName))
        return futures
    }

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

        /** Cable face -> blockstate model rotations `(axis, degrees)`; arm model points north by default. */
        private val CABLE_FACES: List<Pair<String, List<Pair<String, Int>>>> = listOf(
            "north" to listOf("y" to 0),
            "east" to listOf("y" to 90),
            "south" to listOf("y" to 180),
            "west" to listOf("y" to 270),
            "up" to listOf("x" to 90),
            "down" to listOf("x" to 270),
        )
    }
}
