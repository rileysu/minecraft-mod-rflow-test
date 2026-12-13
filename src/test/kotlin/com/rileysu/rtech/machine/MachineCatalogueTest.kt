package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure layer: the machine catalogue lists each registered machine so datagen makes its fronts. */
class MachineCatalogueTest {

    @Test
    fun `the catalogue holds the Combustion Generator at tiers 1 to 2 and the Electric Furnace at tiers 1 to 5`() {
        assertEquals(Tier.ONE..Tier.TWO, Machine.ALL.single { it.id == "combustion_generator" }.tiers)
        assertEquals(Tier.ONE..Tier.FIVE, Machine.ALL.single { it.id == "electric_furnace" }.tiers)
    }

    @Test
    fun `the Bloomery is one tier, has no energy and no Upgrade Kit, and is named without a tier`() {
        assertEquals(Tier.ONE..Tier.ONE, Machine.BLOOMERY.tiers)
        assertTrue(!Machine.BLOOMERY.powered)
        assertTrue(Tier.entries.none { kit -> Tier.entries.any { Machine.BLOOMERY.accepts(kit, it) } })
        assertEquals("Bloomery", Machine.BLOOMERY.nameAt(Tier.ONE))
        assertTrue(Machine.BLOOMERY in Machine.ALL)
    }

    @Test
    fun `other machines are named with their tier's signature material`() {
        assertEquals("Steel Combustion Generator", Machine.COMBUSTION_GENERATOR.nameAt(Tier.TWO))
        assertEquals("Bronze Electric Furnace", Machine.ELECTRIC_FURNACE.nameAt(Tier.ONE))
    }

    @Test
    fun `a machine has a display name from its id`() {
        assertEquals("Combustion Generator", Machine.COMBUSTION_GENERATOR.displayName)
        assertTrue(Machine.ALL.all { it.displayName.first().isUpperCase() })
    }
}
