package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.MachineOutput
import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKind
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.ItemLike
import net.neoforged.neoforge.common.crafting.SizedIngredient

/** Writes one [MachineRecipe] of [kind] that needs a machine at [minTier] and takes [ticks]. */
class MachineRecipeBuilder(private val kind: MachineRecipeKind, private val minTier: Tier, private val ticks: Int) {
    private val inputs = mutableListOf<SizedIngredient>()
    private val outputs = mutableListOf<MachineOutput>()

    /** The next input slot's input: [count] of [ingredient]. */
    fun requires(ingredient: Ingredient, count: Int = 1) = apply { inputs += SizedIngredient(ingredient, count) }

    /** The next output slot's output: [amount] of [item], whose fraction is the chance of one more. */
    fun produces(item: ItemLike, amount: Double) = apply { outputs += MachineOutput(item.asItem(), amount) }

    /** Saves the recipe as `rtech:<name>` with no advancement, since no recipe book shows it. */
    fun save(output: RecipeOutput, name: String) {
        val key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(RTech.MOD_ID, name))
        output.accept(key, MachineRecipe(kind, inputs.toList(), outputs.toList(), minTier, ticks), null)
    }
}
