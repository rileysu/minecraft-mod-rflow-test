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
    fun `a machine has a display name from its id`() {
        assertEquals("Combustion Generator", Machine.COMBUSTION_GENERATOR.displayName)
        assertTrue(Machine.ALL.all { it.displayName.first().isUpperCase() })
    }
}
