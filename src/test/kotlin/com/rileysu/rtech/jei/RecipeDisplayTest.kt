package com.rileysu.rtech.jei

import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.RecipeSummary
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure layer: the JEI display model turns a recipe's amounts, minimum tier and ticks into the labels the plugin draws. */
class RecipeDisplayTest {

    @Test
    fun `an amount above 1 with a fraction shows as a multiplier`() {
        assertEquals("1.5×", RecipeDisplay.amount(1.5))
        assertEquals("13.5×", RecipeDisplay.amount(13.5))
        assertEquals("2.25×", RecipeDisplay.amount(2.25))
        assertEquals("7.875×", RecipeDisplay.amount(7.875))
    }

    @Test
    fun `a whole amount shows without a fraction`() {
        assertEquals("1×", RecipeDisplay.amount(1.0))
        assertEquals("4×", RecipeDisplay.amount(4.0))
    }

    @Test
    fun `an amount below 1 shows as a chance`() {
        assertEquals("10%", RecipeDisplay.amount(0.1))
        assertEquals("50%", RecipeDisplay.amount(0.5))
        assertEquals("12.5%", RecipeDisplay.amount(0.125))
    }

    @Test
    fun `the minimum tier reads as its number`() {
        assertEquals("Requires tier 1", RecipeDisplay.requirement(Tier.ONE))
        assertEquals("Requires tier 2", RecipeDisplay.requirement(Tier.TWO))
    }

    @Test
    fun `the time reads in seconds`() {
        assertEquals("20 s", RecipeDisplay.time(400))
        assertEquals("10 s", RecipeDisplay.time(200))
        assertEquals("0.5 s", RecipeDisplay.time(10))
    }

    @Test
    fun `a recipe has a label per output, its tier and its time`() {
        assertEquals(
            RecipeDisplay(listOf("1.5×", "10%"), "Requires tier 1", "10 s"),
            RecipeDisplay.of(FakeRecipe(listOf(1.5, 0.1), Tier.ONE, 200)),
        )
    }
}

/** A recipe with no Minecraft types, so the pure layer builds one. */
private data class FakeRecipe(override val amounts: List<Double>, override val minTier: Tier, override val ticks: Int) : RecipeSummary
