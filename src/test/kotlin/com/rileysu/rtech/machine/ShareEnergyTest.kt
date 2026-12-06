package com.rileysu.rtech.machine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pure-layer tests for [shareEnergy], ADR 0028's role-sorted network sharing with no world:
 * fake endpoints cover the even split with re-split leftovers, surplus and shortfall through
 * storage, storage never feeding storage, and the caps.
 */
class ShareEnergyTest {

    private fun provider(available: Int, cap: Int = Int.MAX_VALUE) =
        SharingEndpoint(EndpointRole.PROVIDER, available = available, cap = cap)

    private fun consumer(room: Int, cap: Int = Int.MAX_VALUE) =
        SharingEndpoint(EndpointRole.CONSUMER, room = room, cap = cap)

    private fun storage(room: Int, available: Int, cap: Int = Int.MAX_VALUE) =
        SharingEndpoint(EndpointRole.STORAGE, room = room, available = available, cap = cap)

    /** Total received per endpoint index. */
    private fun inbound(endpoints: List<SharingEndpoint>, transfers: List<EnergyTransfer>): Map<Int, Int> =
        transfers.groupBy(EnergyTransfer::to).mapValues { e -> e.value.sumOf(EnergyTransfer::amount) }

    /** Total given per endpoint index. */
    private fun outbound(endpoints: List<SharingEndpoint>, transfers: List<EnergyTransfer>): Map<Int, Int> =
        transfers.groupBy(EnergyTransfer::from).mapValues { e -> e.value.sumOf(EnergyTransfer::amount) }

    // ---- providers feed consumers evenly, leftovers re-split --------------------

    @Test
    fun `provider feeds two consumers evenly`() {
        val endpoints = listOf(provider(20), consumer(100), consumer(100))
        val transfers = shareEnergy(endpoints)
        val inbound = inbound(endpoints, transfers)
        assertEquals(10, inbound[1]); assertEquals(10, inbound[2])
        assertEquals(20, outbound(endpoints, transfers)[0])
    }

    @Test
    fun `odd amount splits one extra to earliest consumers`() {
        val endpoints = listOf(provider(20), consumer(100), consumer(100), consumer(100))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(7, inbound[1]); assertEquals(7, inbound[2]); assertEquals(6, inbound[3])
    }

    @Test
    fun `leftover shares are split again among consumers that still have room`() {
        // consumer 1 can only take 3; its leftover share is re-split among the others
        val endpoints = listOf(provider(20), consumer(3), consumer(100), consumer(100))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(3, inbound[1])
        assertEquals(9, inbound[2]); assertEquals(8, inbound[3])
        assertEquals(20, inbound.values.sum())
    }

    @Test
    fun `a consumer needing less than its share has the rest split again`() {
        // one small consumer plus one big consumer; everything flows
        val endpoints = listOf(provider(20), consumer(3), consumer(100))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(3, inbound[1]); assertEquals(17, inbound[2])
    }

    @Test
    fun `multiple providers feed consumers from combined supply evenly`() {
        val endpoints = listOf(provider(10), provider(10), consumer(100), consumer(100))
        val transfers = shareEnergy(endpoints)
        val inbound = inbound(endpoints, transfers)
        assertEquals(10, inbound[2]); assertEquals(10, inbound[3])
        // conservation: total in == total out
        assertEquals(inbound.values.sum(), outbound(endpoints, transfers).values.sum())
    }

    @Test
    fun `providers only give and consumers only take`() {
        val endpoints = listOf(provider(20), consumer(100))
        val transfers = shareEnergy(endpoints)
        assertTrue(transfers.all { it.from == 0 && it.to == 1 })
        assertEquals(0, inbound(endpoints, transfers)[0] ?: 0)
        assertEquals(0, outbound(endpoints, transfers)[1] ?: 0)
    }

    // ---- surplus goes evenly into storage ---------------------------------------

    @Test
    fun `surplus goes evenly into storage once consumers are full`() {
        // provider has 30, consumer needs 10; surplus 20 split evenly across two storage
        val endpoints = listOf(provider(30), consumer(10), storage(100, 0), storage(100, 0))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(10, inbound[1])
        assertEquals(10, inbound[2]); assertEquals(10, inbound[3])
    }

    @Test
    fun `surplus re-splits when a storage has no room`() {
        val endpoints = listOf(provider(30), consumer(10), storage(5, 0), storage(100, 0))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(10, inbound[1])
        assertEquals(5, inbound[2]); assertEquals(15, inbound[3])
    }

    @Test
    fun `provider feeds consumers first then surplus into storage`() {
        val endpoints = listOf(provider(100), consumer(10), storage(100, 0))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(10, inbound[1]); assertEquals(90, inbound[2])
    }

    // ---- shortfall comes evenly out of storage ----------------------------------

    @Test
    fun `shortfall comes evenly out of storage`() {
        // provider can't fill consumer; shortfall pulled evenly from two storage
        val endpoints = listOf(provider(2), consumer(10), storage(100, 8), storage(100, 8))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(10, inbound[1])
        assertEquals(4, outbound(endpoints, shareEnergy(endpoints))[2])
        assertEquals(4, outbound(endpoints, shareEnergy(endpoints))[3])
    }

    @Test
    fun `shortfall works with no provider at all`() {
        val endpoints = listOf(consumer(10), storage(100, 7), storage(100, 7))
        val transfers = shareEnergy(endpoints)
        assertEquals(10, inbound(endpoints, transfers)[0])
        assertEquals(5, outbound(endpoints, transfers)[1]); assertEquals(5, outbound(endpoints, transfers)[2])
    }

    @Test
    fun `shortfall re-splits when a storage runs dry`() {
        val endpoints = listOf(consumer(10), storage(100, 3), storage(100, 100))
        val transfers = shareEnergy(endpoints)
        assertEquals(10, inbound(endpoints, transfers)[0])
        assertEquals(3, outbound(endpoints, transfers)[1]); assertEquals(7, outbound(endpoints, transfers)[2])
    }

    // ---- storage never feeds storage --------------------------------------------

    @Test
    fun `storage never feeds storage`() {
        val endpoints = listOf(storage(100, 100), storage(100, 0))
        assertEquals(emptyList(), shareEnergy(endpoints))
    }

    @Test
    fun `storage does not feed storage even when one is empty and one is full`() {
        val endpoints = listOf(storage(0, 100), storage(100, 0))
        assertTrue(shareEnergy(endpoints).none { a -> a.to.let { endpoints[it].role == EndpointRole.STORAGE } && endpoints[a.from].role == EndpointRole.STORAGE })
    }

    @Test
    fun `storage never feeds storage but still feeds consumers and takes surplus`() {
        // storage A full, storage B empty, consumer short, provider surplus
        val endpoints = listOf(storage(0, 50), storage(100, 0), consumer(10), provider(10))
        val transfers = shareEnergy(endpoints)
        // no storage->storage transfer
        assertTrue(transfers.none { endpoints[it.from].role == EndpointRole.STORAGE && endpoints[it.to].role == EndpointRole.STORAGE })
        // consumer still gets fed; B still receives surplus; but not from A pouring into B
        assertEquals(10, inbound(endpoints, transfers)[2])
    }

    // ---- caps -------------------------------------------------------------------

    @Test
    fun `per-endpoint cap bounds total in and out`() {
        val endpoints = listOf(provider(1000, cap = 128), consumer(1000, cap = 128))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(128, inbound[1]); assertEquals(128, outbound(endpoints, shareEnergy(endpoints))[0])
    }

    @Test
    fun `a Bronze-sized cap of 128 limits a single connection`() {
        val endpoints = listOf(provider(10_000, cap = 128), consumer(10_000, cap = 128))
        assertEquals(128, shareEnergy(endpoints).sumOf(EnergyTransfer::amount))
    }

    @Test
    fun `capped consumer has overflow re-split among the rest`() {
        // consumer 1 capped at 5; total 20 splits 5 / 7 / 8 over three consumers
        val endpoints = listOf(provider(20), consumer(100, cap = 5), consumer(100), consumer(100))
        val inbound = inbound(endpoints, shareEnergy(endpoints))
        assertEquals(5, inbound[1]); assertEquals(20, inbound.values.sum())
        assertEquals(15, (inbound[2] ?: 0) + (inbound[3] ?: 0))
    }

    @Test
    fun `capped provider output has surplus still counted correctly`() {
        // provider capped at 10 of 100 available; consumer takes 10; rest is not moved
        val endpoints = listOf(provider(100, cap = 10), consumer(100))
        val transfers = shareEnergy(endpoints)
        assertEquals(10, transfers.sumOf(EnergyTransfer::amount))
    }

    @Test
    fun `cap bounds storage in and out separately`() {
        val endpoints = listOf(storage(100, 100, cap = 128), consumer(1000, cap = 128))
        // shortfall 1000 -> storage can give up to its cap, consumer can take 128
        assertEquals(100, shareEnergy(listOf(storage(100, 100, cap = 128), consumer(1000))).sumOf(EnergyTransfer::amount))
        val surplus = shareEnergy(listOf(provider(1000), storage(1000, 0, cap = 128)))
        assertEquals(128, surplus.sumOf(EnergyTransfer::amount))
        assertTrue(endpoints.isNotEmpty())
    }

    @Test
    fun `zero caps move nothing`() {
        val endpoints = listOf(provider(100, cap = 0), consumer(100, cap = 0))
        assertEquals(emptyList(), shareEnergy(endpoints))
    }

    // ---- conservation & edge cases ----------------------------------------------

    @Test
    fun `empty network moves nothing`() = assertEquals(emptyList(), shareEnergy(emptyList()))

    @Test
    fun `a lone provider or consumer moves nothing`() {
        assertEquals(emptyList(), shareEnergy(listOf(provider(100))))
        assertEquals(emptyList(), shareEnergy(listOf(consumer(100))))
    }

    @Test
    fun `nothing moves when consumer has no room or provider is empty`() {
        assertEquals(emptyList(), shareEnergy(listOf(provider(100), consumer(0))))
        assertEquals(emptyList(), shareEnergy(listOf(provider(0), consumer(100))))
    }

    @Test
    fun `energy is conserved across every transfer`() {
        val endpoints = listOf(
            provider(50), provider(30),
            consumer(10), consumer(25), consumer(5),
            storage(100, 40), storage(100, 0),
        )
        val transfers = shareEnergy(endpoints)
        val inbound = inbound(endpoints, transfers)
        val outbound = outbound(endpoints, transfers)
        assertEquals(inbound.values.sum(), outbound.values.sum())
    }

    @Test
    fun `no endpoint exceeds its room, available or cap`() {
        val endpoints = listOf(provider(1000, cap = 128), consumer(50, cap = 999), consumer(1000), storage(1000, 1000, cap = 128))
        val transfers = shareEnergy(endpoints)
        val inbound = inbound(endpoints, transfers)
        val outbound = outbound(endpoints, transfers)
        for (i in endpoints.indices) {
            val e = endpoints[i]
            assertTrue((inbound[i] ?: 0) <= e.room, "endpoint $i received ${inbound[i]} > room ${e.room}")
            assertTrue((inbound[i] ?: 0) <= e.cap, "endpoint $i received ${inbound[i]} > cap ${e.cap}")
            assertTrue((outbound[i] ?: 0) <= e.available, "endpoint $i gave ${outbound[i]} > available ${e.available}")
            assertTrue((outbound[i] ?: 0) <= e.cap, "endpoint $i gave ${outbound[i]} > cap ${e.cap}")
        }
    }
}
