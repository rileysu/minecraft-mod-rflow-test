package com.rileysu.rtech.recipe

import kotlin.math.floor
import kotlin.random.Random

/**
 * Rolls an output's [amount], its expected count, into a count (ADR 0017): the whole part is certain and the
 * fraction is the chance of one more, so 1.5 gives 1 or 2 with the same chance and its mean is 1.5.
 */
fun rollAmount(amount: Double, random: Random): Int {
    val whole = floor(amount)
    val extra = if (random.nextDouble() < amount - whole) 1 else 0
    return whole.toInt() + extra
}
