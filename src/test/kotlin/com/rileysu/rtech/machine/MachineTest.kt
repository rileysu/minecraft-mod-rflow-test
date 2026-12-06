package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ADR 0014 Upgrade Kit: kit tier exactly one above the machine's, within the machine's tier range. */
class MachineTest {

    private val furnace = Machine.ELECTRIC_FURNACE
    private val generator = Machine.COMBUSTION_GENERATOR

    @Test
    fun `a kit one tier above the machine raises it`() {
        assertTrue(furnace.canRaise(Tier.ONE, Tier.TWO), "steel kit raises a tier-1 furnace to tier 2")
        assertTrue(furnace.canRaise(Tier.TWO, Tier.THREE), "invar kit raises a tier-2 furnace to tier 3")
    }

    @Test
    fun `a kit is refused on a machine already at its tier`() {
        assertFalse(furnace.canRaise(Tier.TWO, Tier.TWO), "steel kit refused on a tier-2 furnace")
    }

    @Test
    fun `a kit more than one tier above is refused`() {
        assertFalse(furnace.canRaise(Tier.ONE, Tier.THREE), "invar kit skips tier 2 on a tier-1 furnace")
    }

    @Test
    fun `a kit at or below the machine's tier is refused`() {
        assertFalse(furnace.canRaise(Tier.TWO, Tier.ONE), "bronze kit cannot lower a tier-2 furnace")
    }

    @Test
    fun `a kit targeting a tier outside the machine's range is refused`() {
        // Combustion Generator spans tiers 1..2; a tier-3 kit has no target
        assertFalse(generator.canRaise(Tier.TWO, Tier.THREE), "kit above the generator's top tier refused")
        // a tier-2 kit on an already-tier-2 generator is not one above
        assertFalse(generator.canRaise(Tier.TWO, Tier.TWO), "kit on tier-2 generator refused")
    }

    @Test
    fun `a steel kit raises a tier-1 combustion generator`() {
        assertTrue(generator.canRaise(Tier.ONE, Tier.TWO), "steel kit raises tier-1 generator to tier 2")
    }
}
