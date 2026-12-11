package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure layer: a status survives the 16-bit words a menu syncs, even for a tier 5 buffer of 2,560,000 FE. */
class MachineStatusTest {

    private fun roundTrip(status: MachineStatus): MachineStatus {
        // A menu sends each word as a signed short, so the receiving side sees negative values for words above 32,767.
        val received = List(MachineStatus.WORDS) { status.word(it).toShort().toInt() }
        return MachineStatus.of { received[it] }
    }

    @Test
    fun `a status with energy beyond 16 bits survives the words`() {
        val status = MachineStatus(energy = 2_559_999, capacity = 2_560_000, progress = Progress(150, 200))
        assertEquals(status, roundTrip(status))
    }

    @Test
    fun `an empty status survives the words`() {
        assertEquals(MachineStatus.EMPTY, roundTrip(MachineStatus.EMPTY))
    }

    @Test
    fun `progress is a fraction clamped to 0 through 1 and 0 without a total`() {
        assertEquals(0.75f, Progress(150, 200).fraction)
        assertEquals(0f, Progress.NONE.fraction)
        assertEquals(1f, Progress(300, 200).fraction)
        assertTrue(Progress(1, 200).isActive)
        assertTrue(!Progress.NONE.isActive)
    }
}
