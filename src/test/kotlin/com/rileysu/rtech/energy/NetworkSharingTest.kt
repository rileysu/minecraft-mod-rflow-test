package com.rileysu.rtech.energy

import com.rileysu.rtech.energy.EnergyEndpoint.Consumer
import com.rileysu.rtech.energy.EnergyEndpoint.Provider
import com.rileysu.rtech.energy.EnergyEndpoint.Storage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure layer: what an Energy network moves each tick between fake endpoints, with no world (ADR 0028). */
class NetworkSharingTest {

    /** Net energy each endpoint gives (negative) or receives (positive), lined up with [endpoints]. */
    private fun net(endpoints: List<EnergyEndpoint>): List<Int> {
        val transfers = NetworkSharing.share(endpoints)
        return endpoints.indices.map { i ->
            transfers.filter { it.to == i }.sumOf { it.amount } - transfers.filter { it.from == i }.sumOf { it.amount }
        }
    }

    @Test
    fun `providers feed consumers evenly`() {
        assertEquals(listOf(-20, 10, 10), net(listOf(Provider(20, CAP), Consumer(100, CAP), Consumer(100, CAP))))
    }

    @Test
    fun `re-splits what a nearly full consumer cannot take among the others`() {
        assertEquals(listOf(-20, 3, 9, 8), net(listOf(Provider(20, CAP), Consumer(3, CAP), Consumer(100, CAP), Consumer(100, CAP))))
    }

    @Test
    fun `providers give evenly towards what the consumers need`() {
        assertEquals(listOf(-5, -5, 10), net(listOf(Provider(100, CAP), Provider(100, CAP), Consumer(10, CAP))))
    }

    @Test
    fun `surplus goes evenly into storage after consumers are full`() {
        assertEquals(
            listOf(-30, 10, 10, 10),
            net(listOf(Provider(30, CAP), Consumer(10, CAP), Storage(room = 100, available = 0, cap = CAP), Storage(room = 100, available = 50, cap = CAP))),
        )
    }

    @Test
    fun `shortfall comes evenly out of storage`() {
        assertEquals(
            listOf(-10, -10, 20),
            net(listOf(Storage(room = 0, available = 100, cap = CAP), Storage(room = 0, available = 100, cap = CAP), Consumer(20, CAP))),
        )
    }

    @Test
    fun `provider energy covers consumers before storage gives any`() {
        assertEquals(
            listOf(-10, -5, 15),
            net(listOf(Provider(10, CAP), Storage(room = 0, available = 100, cap = CAP), Consumer(15, CAP))),
        )
    }

    @Test
    fun `storage never feeds storage`() {
        val batteries = listOf(Storage(room = 0, available = 100, cap = CAP), Storage(room = 100, available = 0, cap = CAP))
        assertTrue(NetworkSharing.share(batteries).isEmpty())
    }

    @Test
    fun `a connection cap limits what a provider gives`() {
        assertEquals(listOf(-128, 128), net(listOf(Provider(1_000, 128), Consumer(1_000, CAP))))
    }

    @Test
    fun `a connection cap limits what a consumer takes and the rest goes to the others`() {
        assertEquals(listOf(-300, 128, 172), net(listOf(Provider(300, CAP), Consumer(1_000, 128), Consumer(1_000, CAP))))
    }

    @Test
    fun `a connection cap limits what storage takes and gives`() {
        assertEquals(
            listOf(-100, 100, 0),
            net(listOf(Provider(500, CAP), Storage(room = 1_000, available = 0, cap = 100), Storage(room = 0, available = 9, cap = CAP))),
        )
        assertEquals(listOf(-100, 100), net(listOf(Storage(room = 0, available = 1_000, cap = 100), Consumer(1_000, CAP))))
    }

    @Test
    fun `moves nothing without a provider or storage that can give, or without room`() {
        assertTrue(NetworkSharing.share(listOf(Consumer(10, CAP), Consumer(10, CAP))).isEmpty())
        assertTrue(NetworkSharing.share(listOf(Provider(10, CAP))).isEmpty())
        assertTrue(NetworkSharing.share(listOf(Provider(10, CAP), Consumer(0, CAP))).isEmpty())
        assertTrue(NetworkSharing.share(emptyList()).isEmpty())
    }

    private companion object {
        /** A link with no cap. */
        const val CAP = Int.MAX_VALUE
    }
}
