package com.rileysu.rtech.battery

import com.rileysu.rtech.cable.CableTier
import com.rileysu.rtech.material.Tier
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * ADR 0011 Battery sizing: the Bronze Battery holds 100,000 FE and the Steel Battery 400,000 FE,
 * and each inserts and extracts at its tier's cable limit (128 / 512 FE/t). Pure layer, no world.
 */
class BatteryStatsTest {

    @Test
    fun `Bronze Battery holds 100k FE and moves at the Bronze cable limit`() {
        assertEquals(100_000, BatteryStats.capacity(Tier.ONE))
        assertEquals(CableTier.BRONZE.connectionLimit, BatteryStats.rate(Tier.ONE))
    }

    @Test
    fun `Steel Battery holds 400k FE and moves at the Steel cable limit`() {
        assertEquals(400_000, BatteryStats.capacity(Tier.TWO))
        assertEquals(CableTier.STEEL.connectionLimit, BatteryStats.rate(Tier.TWO))
    }

    @Test
    fun `capacity scales by four and rate by four per tier`() {
        // one tier up quadruples both, matching ADR 0011's x4 rule
        assertEquals(BatteryStats.capacity(Tier.ONE) * 4, BatteryStats.capacity(Tier.TWO))
        assertEquals(BatteryStats.rate(Tier.ONE) * 4, BatteryStats.rate(Tier.TWO))
    }
}