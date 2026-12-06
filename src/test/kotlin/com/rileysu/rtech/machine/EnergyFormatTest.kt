package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals

/** Short k/M FE labels + exact-FE tooltips (spec #48 screens). */
class EnergyFormatTest {

    @Test fun `below 1k has no suffix`() {
        assertEquals("0", EnergyFormat.short(0))
        assertEquals("999", EnergyFormat.short(999))
    }

    @Test fun `k suffix from 1k, one decimal, trimmed`() {
        assertEquals("1k", EnergyFormat.short(1_000))
        assertEquals("1.5k", EnergyFormat.short(1_500))
        assertEquals("12.3k", EnergyFormat.short(12_345))
        assertEquals("10k", EnergyFormat.short(10_000))
        assertEquals("999.9k", EnergyFormat.short(999_900))
    }

    @Test fun `M suffix from 1M, one decimal, trimmed`() {
        assertEquals("1M", EnergyFormat.short(1_000_000))
        assertEquals("1.5M", EnergyFormat.short(1_500_000))
        assertEquals("100M", EnergyFormat.short(100_000_000))
    }

    @Test fun `exact FE is full integer with FE suffix`() {
        assertEquals("0 FE", EnergyFormat.exactFe(0))
        assertEquals("1234 FE", EnergyFormat.exactFe(1_234))
        assertEquals("10000 FE", EnergyFormat.exactFe(10_000))
        assertEquals("1000000 FE", EnergyFormat.exactFe(1_000_000))
    }
}
