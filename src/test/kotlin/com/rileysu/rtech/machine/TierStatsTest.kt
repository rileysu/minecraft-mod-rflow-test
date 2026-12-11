package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure layer: machine speed, energy and generator numbers follow ADR 0011 and ADR 0026. */
class TierStatsTest {

    @Test
    fun `tier 1 processor draws 10 FE per tick and takes 200 ticks with a 10,000 FE buffer`() {
        val stats = ProcessorStats.of(Tier.ONE)

        assertEquals(10, stats.fePerTick)
        assertEquals(200, stats.ticksPerOperation)
        assertEquals(10_000, stats.buffer)
    }

    @Test
    fun `tier 2 processor draws 40 FE per tick and takes 100 ticks with a 40,000 FE buffer`() {
        val stats = ProcessorStats.of(Tier.TWO)

        assertEquals(40, stats.fePerTick)
        assertEquals(100, stats.ticksPerOperation)
        assertEquals(40_000, stats.buffer)
    }

    @Test
    fun `an operation costs twice the energy of the tier before`() {
        val costs = Tier.entries.map { ProcessorStats.of(it).fePerOperation }

        assertEquals(listOf(2_000, 4_000, 8_000, 16_000, 32_000), costs)
    }

    @Test
    fun `tier 5 processor takes 12 and a half ticks, so 13 whole ticks`() {
        assertEquals(13, ProcessorStats.of(Tier.FIVE).ticksPerOperation)
    }

    @Test
    fun `tier 1 generator outputs 20 FE per tick, burns 1 tick of fuel per tick and buffers 10,000 FE`() {
        val stats = GeneratorStats.of(Tier.ONE)

        assertEquals(20, stats.outputPerTick)
        assertEquals(1, stats.burnPerTick)
        assertEquals(10_000, stats.buffer)
    }

    @Test
    fun `tier 2 generator outputs 80 FE per tick and burns fuel 4 times faster`() {
        val stats = GeneratorStats.of(Tier.TWO)

        assertEquals(80, stats.outputPerTick)
        assertEquals(4, stats.burnPerTick)
        assertEquals(40_000, stats.buffer)
    }

    @Test
    fun `a coal of 1600 burn ticks gives 32,000 FE at every tier`() {
        Tier.entries.forEach { assertEquals(32_000, GeneratorStats.energyOf(burnTicks = 1_600)) }
    }
}
