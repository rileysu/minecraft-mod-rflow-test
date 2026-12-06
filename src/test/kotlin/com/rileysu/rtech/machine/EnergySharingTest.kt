package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure-layer tests for [shareEvenly], ADR 0028's even split with re-split leftovers and caps. */
class EnergySharingTest {

    @Test
    fun `splits evenly across targets`() {
        assertEquals(listOf(10, 10), shareEvenly(20, listOf(EnergyTarget(100), EnergyTarget(100))))
        assertEquals(listOf(10, 10, 10), shareEvenly(30, listOf(EnergyTarget(100), EnergyTarget(100), EnergyTarget(100))))
    }

    @Test
    fun `distributes remainder one extra to earliest targets`() {
        assertEquals(listOf(7, 7, 6), shareEvenly(20, listOf(EnergyTarget(100), EnergyTarget(100), EnergyTarget(100))))
    }

    @Test
    fun `zero amount or no targets moves nothing`() {
        assertEquals(listOf(0, 0), shareEvenly(0, listOf(EnergyTarget(100), EnergyTarget(100))))
        assertEquals(emptyList(), shareEvenly(10, emptyList()))
        assertEquals(listOf(-0 + 0, 0), shareEvenly(-5, listOf(EnergyTarget(100), EnergyTarget(100))))
    }

    @Test
    fun `a saturated target has its shortfall re-split among the others`() {
        // first can only take 3; the other 17 is split across the remaining two
        assertEquals(listOf(3, 9, 8), shareEvenly(20, listOf(EnergyTarget(3), EnergyTarget(100), EnergyTarget(100))))
    }

    @Test
    fun `leftover from a consumer needing less is split again among the others`() {
        // first target room 3; the 17 it can't take goes entirely to the other target
        assertEquals(listOf(3, 17), shareEvenly(20, listOf(EnergyTarget(3), EnergyTarget(100))))
        // amount exceeds total room -> sum == total room
        val t = shareEvenly(1000, listOf(EnergyTarget(3), EnergyTarget(4)))
        assertEquals(7, t.sum())
        assertEquals(3, t[0]); assertEquals(4, t[1])
    }

    @Test
    fun `per-target cap limits each share and re-splits overflow`() {
        // each target capped at 5; two targets -> total 10 even though room is huge
        assertEquals(listOf(5, 5), shareEvenly(20, listOf(EnergyTarget(100, cap = 5), EnergyTarget(100, cap = 5))))
        // one capped target, overflow goes to the uncapped one
        assertEquals(listOf(5, 15), shareEvenly(20, listOf(EnergyTarget(100, cap = 5), EnergyTarget(100))))
    }

    @Test
    fun `targets with no room are skipped`() {
        assertEquals(listOf(0, 20), shareEvenly(20, listOf(EnergyTarget(0), EnergyTarget(100))))
    }

    @Test
    fun `never exceeds amount, total room or total cap`() {
        assertEquals(3, shareEvenly(3, listOf(EnergyTarget(100), EnergyTarget(100))).sum())
        assertEquals(5, shareEvenly(100, listOf(EnergyTarget(2), EnergyTarget(3))).sum())
        assertEquals(4, shareEvenly(100, listOf(EnergyTarget(100, cap = 2), EnergyTarget(100, cap = 2))).sum())
    }
}
