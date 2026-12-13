package com.rileysu.rtech.jei

import com.rileysu.rtech.recipe.MachineRecipe

/** The labels of a [MachineRecipe], from the same amounts, tier and ticks the machine runs it with. It holds no JEI types. */
fun MachineRecipe.labels(): RecipeDisplay = RecipeDisplay.of(RecipeSummary(outputs.map { it.amount }, minTier, ticks))
