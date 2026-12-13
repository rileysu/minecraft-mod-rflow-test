package com.rileysu.rtech.recipe

import kotlin.random.Random
import net.minecraft.util.RandomSource

/** Draws from this Minecraft random source as a Kotlin [Random], so [rollAmount] works on a level's own random. */
fun RandomSource.asKotlinRandom(): Random {
    val source = this
    return object : Random() {
        override fun nextBits(bitCount: Int): Int = if (bitCount == 0) 0 else source.nextInt() ushr (Int.SIZE_BITS - bitCount)
    }
}
