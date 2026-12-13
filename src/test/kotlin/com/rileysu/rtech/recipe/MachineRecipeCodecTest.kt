package com.rileysu.rtech.recipe

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import kotlin.test.Test
import kotlin.test.assertTrue
import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap

/** NeoForge-loaded layer: a recipe with more inputs or outputs than its machine has slots fails when it decodes. */
class MachineRecipeCodecTest {

    private fun decode(kind: MachineRecipeKind, inputs: Int, outputs: Int) = MachineRecipe.codec(kind).codec().parse(
        JsonOps.INSTANCE,
        JsonParser.parseString(
            """
            {
              "inputs": [${List(inputs) { """{"ingredient": "minecraft:raw_iron", "count": 1}""" }.joinToString()}],
              "outputs": [${List(outputs) { """{"item": "minecraft:iron_ingot", "amount": 1.5}""" }.joinToString()}],
              "min_tier": 1,
              "ticks": 200
            }
            """,
        ),
    )

    @Test
    fun `a recipe that fits its machine decodes`() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val crushing = MachineRecipeKinds.CRUSHING
        assertTrue(decode(crushing, crushing.inputSlots, crushing.outputSlots).result().isPresent)
    }

    @Test
    fun `a recipe with more outputs than the machine has slots fails with a message`() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val crushing = MachineRecipeKinds.CRUSHING
        val error = decode(crushing, 1, crushing.outputSlots + 1).error().orElseThrow().message()
        assertTrue("rtech:crushing machines have 2 output slots but the recipe has 3 outputs" in error, error)
    }

    @Test
    fun `a recipe with more inputs than the machine has slots fails with a message`() {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
        val crushing = MachineRecipeKinds.CRUSHING
        val error = decode(crushing, crushing.inputSlots + 1, 1).error().orElseThrow().message()
        assertTrue("rtech:crushing machines have 1 input slots but the recipe has 2 inputs" in error, error)
    }
}
