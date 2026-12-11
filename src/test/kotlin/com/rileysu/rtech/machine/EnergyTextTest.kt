package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure layer: short labels use k and M suffixes, tooltips show exact FE, and the bar fills in whole pixels. */
class EnergyTextTest {

    @Test
    fun `short labels use k and M suffixes`() {
        val labels = listOf(0, 999, 1_000, 10_000, 12_500, 100_000, 999_999, 1_000_000, 2_560_000)
            .associateWith(EnergyText::short)
        assertEquals(
            mapOf(
                0 to "0", 999 to "999", 1_000 to "1k", 10_000 to "10k", 12_500 to "12.5k", 100_000 to "100k",
                999_999 to "999.99k", 1_000_000 to "1M", 2_560_000 to "2.56M",
            ),
            labels,
        )
    }

    @Test
    fun `tooltips show exact FE with separators`() {
        assertEquals("1,234 / 40,000 FE", EnergyText.exact(1_234, 40_000))
    }

    @Test
    fun `the bar fills in whole pixels and shows any energy as at least one pixel`() {
        assertEquals(0, EnergyText.barFill(0, 10_000, 52))
        assertEquals(1, EnergyText.barFill(1, 10_000, 52))
        assertEquals(26, EnergyText.barFill(5_000, 10_000, 52))
        assertEquals(52, EnergyText.barFill(10_000, 10_000, 52))
        assertEquals(0, EnergyText.barFill(5, 0, 52))
    }
}
