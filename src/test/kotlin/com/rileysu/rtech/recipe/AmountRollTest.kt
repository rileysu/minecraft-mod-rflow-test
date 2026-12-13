package com.rileysu.rtech.recipe

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure layer: an output's `amount` rolls into a count, its whole part certain and its fraction the chance of one more. */
class AmountRollTest {

    @Test
    fun `a whole amount always gives exactly that many`() {
        val random = Random(1)
        assertTrue(List(1_000) { rollAmount(4.0, random) }.all { it == 4 })
    }

    @Test
    fun `a fractional amount gives its floor or its ceiling and nothing else`() {
        val random = Random(2)
        assertEquals(setOf(1, 2), List(1_000) { rollAmount(1.5, random) }.toSet())
    }

    @Test
    fun `an amount under 1 gives nothing or one`() {
        val random = Random(3)
        assertEquals(setOf(0, 1), List(1_000) { rollAmount(0.1, random) }.toSet())
    }

    @Test
    fun `the mean count is the amount`() {
        val random = Random(4)
        listOf(0.1, 1.5, 2.25, 7.875, 13.5).forEach { amount ->
            val mean = List(ROLLS) { rollAmount(amount, random) }.average()
            assertEquals(amount, mean, 0.02, "mean of $amount")
        }
    }

    @Test
    fun `the chance of one more is the fraction`() {
        val random = Random(5)
        val extra = List(ROLLS) { rollAmount(2.25, random) }.count { it == 3 }.toDouble() / ROLLS
        assertEquals(0.25, extra, 0.01)
    }

    @Test
    fun `the lowest roll gives the ceiling and the highest roll gives the floor`() {
        val lowest = object : Random() {
            override fun nextBits(bitCount: Int) = 0
        }
        val highest = object : Random() {
            override fun nextBits(bitCount: Int) = -1 ushr (Int.SIZE_BITS - bitCount)
        }
        assertEquals(2, rollAmount(1.5, lowest))
        assertEquals(1, rollAmount(1.5, highest))
    }

    private companion object {
        const val ROLLS = 100_000
    }
}
