package com.rileysu.rtech.energy

import com.rileysu.rtech.machine.EvenSplit

/**
 * One block an Energy network touches, as one connection with a [cap] in FE per tick (ADR 0028). The role
 * is the type: a provider only gives, a consumer only takes and storage does both.
 */
sealed interface EnergyEndpoint {
    /** The most one tick can move through this connection. */
    val cap: Int

    /** FE it can give now, 0 when it never gives. */
    val giveable: Int

    /** FE it can take now, 0 when it never takes. */
    val takeable: Int

    data class Provider(val available: Int, override val cap: Int) : EnergyEndpoint {
        override val giveable get() = minOf(available, cap)
        override val takeable get() = 0
    }

    data class Consumer(val room: Int, override val cap: Int) : EnergyEndpoint {
        override val giveable get() = 0
        override val takeable get() = minOf(room, cap)
    }

    data class Storage(val room: Int, val available: Int, override val cap: Int) : EnergyEndpoint {
        override val giveable get() = minOf(available, cap)
        override val takeable get() = minOf(room, cap)
    }
}

/** [amount] FE that moves from the endpoint at index [from] to the one at index [to]. */
data class EnergyTransfer(val from: Int, val to: Int, val amount: Int)

/** [amount] FE for the endpoint at index [endpoint]. */
private data class Share(val endpoint: Int, val amount: Int)

/** The rules an Energy network follows each tick, with no world (ADR 0028). */
object NetworkSharing {

    /**
     * The transfers one tick makes between [endpoints]. Providers feed consumers evenly, any surplus goes
     * evenly into storage, any shortfall comes evenly out of storage, and storage never feeds storage.
     * Whatever an endpoint cannot take or give is split again among the rest, and no endpoint moves more
     * than its cap.
     */
    fun share(endpoints: List<EnergyEndpoint>): List<EnergyTransfer> {
        val providers = endpoints.indices.filter { endpoints[it] is EnergyEndpoint.Provider }
        val consumers = endpoints.indices.filter { endpoints[it] is EnergyEndpoint.Consumer }
        val storage = endpoints.indices.filter { endpoints[it] is EnergyEndpoint.Storage }
        fun List<Int>.takeable() = map { endpoints[it].takeable }
        fun List<Int>.giveable() = map { endpoints[it].giveable }

        val supply = providers.giveable().sumClamped()
        val toConsumers = EvenSplit.share(supply, consumers.takeable())
        val toStorage = EvenSplit.share(supply - toConsumers.sum(), storage.takeable())
        val fromProviders = EvenSplit.share(toConsumers.sum() + toStorage.sum(), providers.giveable())

        val shortfall = consumers.takeable().zip(toConsumers) { wanted, given -> wanted - given }
        val fromStorage = EvenSplit.share(shortfall.sumClamped(), storage.giveable())
        val toShortConsumers = EvenSplit.share(fromStorage.sum(), shortfall)

        fun List<Int>.shares(amounts: List<Int>) = zip(amounts, ::Share)
        return match(providers.shares(fromProviders), consumers.shares(toConsumers) + storage.shares(toStorage)) +
            match(storage.shares(fromStorage), consumers.shares(toShortConsumers))
    }

    private fun List<Int>.sumClamped(): Int = sumOf { it.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /** Pairs each source's amount with the sinks in order, where the totals are equal. */
    private fun match(sources: List<Share>, sinks: List<Share>): List<EnergyTransfer> {
        val transfers = mutableListOf<EnergyTransfer>()
        val left = sources.map { it.amount }.toMutableList()
        var source = 0
        for ((sink, wanted) in sinks) {
            var owed = wanted
            while (owed > 0) {
                while (left[source] == 0) source++
                val amount = minOf(owed, left[source])
                transfers += EnergyTransfer(sources[source].endpoint, sink, amount)
                left[source] -= amount
                owed -= amount
            }
        }
        return transfers
    }
}
