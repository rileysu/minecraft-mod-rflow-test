package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure layer: the shared layout puts each machine's slots in the same places. */
class MachineGuiTest {

    @Test
    fun `one input and one output sit either side of the progress`() {
        val slots = MachineGui.slots(SlotLayout(inputs = 1, outputs = 1))
        assertEquals(listOf(SlotSpot(56, 35), SlotSpot(116, 35)), slots)
    }

    @Test
    fun `several slots in a role stack in a column and never overlap`() {
        val slots = MachineGui.slots(SlotLayout(inputs = 2, outputs = 2))
        assertEquals(4, slots.toSet().size)
        assertEquals(slots[0].x, slots[1].x)
        assertTrue(slots[1].y - slots[0].y >= 18)
    }

    @Test
    fun `machines show the progress they are meant to`() {
        assertEquals(ProgressStyle.FLAME, Machine.COMBUSTION_GENERATOR.progress)
        assertEquals(ProgressStyle.ARROW, Machine.ELECTRIC_FURNACE.progress)
    }
}
