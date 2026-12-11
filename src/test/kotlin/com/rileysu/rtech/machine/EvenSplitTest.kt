package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure layer: an even split of energy over receivers that each accept a limited amount (ADR 0028). */
class EvenSplitTest {

    @Test
    fun `splits evenly when every receiver has room`() {
        assertEquals(listOf(10, 10), EvenSplit.share(20, listOf(100, 100)))
    }

    @Test
    fun `re-splits what a nearly full receiver cannot take among the others`() {
        assertEquals(listOf(3, 9, 8), EvenSplit.share(20, listOf(3, 100, 100)))
    }

    @Test
    fun `gives each receiver no more than it accepts`() {
        assertEquals(listOf(2, 5, 50), EvenSplit.share(1_000, listOf(2, 5, 50)))
    }

    @Test
    fun `hands the indivisible remainder to the earliest receivers`() {
        assertEquals(listOf(4, 3, 3), EvenSplit.share(10, listOf(100, 100, 100)))
    }

    @Test
    fun `shares nothing with no receivers or no energy`() {
        assertEquals(emptyList(), EvenSplit.share(10, emptyList()))
        assertEquals(listOf(0, 0), EvenSplit.share(0, listOf(5, 5)))
    }
}
