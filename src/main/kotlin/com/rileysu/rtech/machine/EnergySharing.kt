package com.rileysu.rtech.machine

/**
 * One target of a push, as ADR 0028's sharing sees it: [room] it can still accept, [cap] the most
 * one connection may carry in a tick. Both non-negative.
 */
data class EnergyTarget(val room: Int, val cap: Int = Int.MAX_VALUE)

/** How one endpoint of an Energy network can move energy in a tick (ADR 0028). */
enum class EndpointRole {
    /** Only gives energy. */
    PROVIDER,

    /** Only takes energy. */
    CONSUMER,

    /** Both gives and takes; surplus goes in, shortfall comes out; never feeds storage. */
    STORAGE,
}

/**
 * One endpoint in pure network sharing (ADR 0028). [room] is energy it can still accept
 * (consumer/storage), [available] energy it can still give (provider/storage), [cap] the most it
 * can move in or out this call (its total per-connection cap; links between cables have no cap).
 * Unused fields for a role are ignored. All values are clamped non-negative.
 */
data class SharingEndpoint(
    val role: EndpointRole,
    val room: Int = 0,
    val available: Int = 0,
    val cap: Int = Int.MAX_VALUE,
)

/** One computed movement of [amount] FE from endpoint [from] to endpoint [to] (indices). */
data class EnergyTransfer(val from: Int, val to: Int, val amount: Int)

/**
 * Pure network sharing (ADR 0028). Sorts [endpoints] by role and computes each transfer for one
 * tick, no world: **providers feed consumers evenly** (leftover shares from a consumer needing
 * less are split again among the others); **surplus goes evenly into storage** (providers left
 * over once consumers are full); **shortfall comes evenly out of storage** (consumers still
 * short once providers are spent); **storage never feeds storage**; providers are only ever a
 * transfer source and consumers only ever a target. Every endpoint's total in and total out
 * respect its [SharingEndpoint.room]/[SharingEndpoint.available] and [SharingEndpoint.cap];
 * transfers never move energy between two storage endpoints. Conservation holds: total energy
 * moved in across the network equals total energy moved out.
 */
fun shareEnergy(endpoints: List<SharingEndpoint>): List<EnergyTransfer> {
    val n = endpoints.size
    if (n == 0) return emptyList()

    val cap = IntArray(n) { endpoints[it].cap.coerceAtLeast(0) }
    val roomLeft = IntArray(n) { endpoints[it].room.coerceAtLeast(0) }
    val availLeft = IntArray(n) { endpoints[it].available.coerceAtLeast(0) }
    val inTotal = IntArray(n)
    val outTotal = IntArray(n)
    val transfers = mutableListOf<EnergyTransfer>()

    fun canIn(i: Int) = endpoints[i].role != EndpointRole.PROVIDER
    fun canOut(i: Int) = endpoints[i].role != EndpointRole.CONSUMER
    fun inRemaining(i: Int) = if (canIn(i)) minOf(roomLeft[i], cap[i] - inTotal[i]) else 0
    fun outRemaining(i: Int) = if (canOut(i)) minOf(availLeft[i], cap[i] - outTotal[i]) else 0

    /** Splits [amount] evenly across [sources]/[targets], pairs matched totals, applies. */
    fun match(amount: Int, sources: List<Int>, targets: List<Int>, outCap: (Int) -> Int, inCap: (Int) -> Int) {
        if (amount <= 0 || sources.isEmpty() || targets.isEmpty()) return
        val fromShares = shareEvenly(amount, sources.map { EnergyTarget(outCap(it)) })
        val toShares = shareEvenly(amount, targets.map { EnergyTarget(inCap(it)) })
        // match provider totals to consumer totals; totals are equal, pairing order-free
        val pairs = matchTotals(sources, fromShares, targets, toShares)
        for ((from, to, amt) in pairs) {
            if (amt <= 0) continue
            transfers += EnergyTransfer(from, to, amt)
            outTotal[from] += amt
            inTotal[to] += amt
            availLeft[from] -= amt
            roomLeft[to] -= amt
        }
    }

    // Stage 1: pure providers feed consumers evenly.
    run {
        val providers = (0 until n).filter { endpoints[it].role == EndpointRole.PROVIDER && outRemaining(it) > 0 }
        val consumers = (0 until n).filter { endpoints[it].role == EndpointRole.CONSUMER && inRemaining(it) > 0 }
        val total = minOf(providers.sumOf(::outRemaining), consumers.sumOf(::inRemaining))
        match(total, providers, consumers, ::outRemaining, ::inRemaining)
    }

    // Stage 2: shortfall comes evenly out of storage.
    run {
        val shortConsumers = (0 until n).filter { endpoints[it].role == EndpointRole.CONSUMER && inRemaining(it) > 0 }
        val storage = (0 until n).filter { endpoints[it].role == EndpointRole.STORAGE && outRemaining(it) > 0 }
        val total = minOf(shortConsumers.sumOf(::inRemaining), storage.sumOf(::outRemaining))
        match(total, storage, shortConsumers, ::outRemaining, ::inRemaining)
    }

    // Stage 3: surplus from pure providers goes evenly into storage.
    run {
        val providers = (0 until n).filter { endpoints[it].role == EndpointRole.PROVIDER && outRemaining(it) > 0 }
        val storage = (0 until n).filter { endpoints[it].role == EndpointRole.STORAGE && inRemaining(it) > 0 }
        val total = minOf(providers.sumOf(::outRemaining), storage.sumOf(::inRemaining))
        match(total, providers, storage, ::outRemaining, ::inRemaining)
    }

    return transfers
}

/** Pairs source totals to target totals (equal sums); returns (from, to, amount) triples. */
private fun matchTotals(
    sources: List<Int>,
    fromShares: List<Int>,
    targets: List<Int>,
    toShares: List<Int>,
): List<Triple<Int, Int, Int>> {
    val result = mutableListOf<Triple<Int, Int, Int>>()
    var si = 0
    var ti = 0
    var sourceLeft = fromShares.getOrElse(0) { 0 }
    var targetLeft = toShares.getOrElse(0) { 0 }
    while (si < sources.size && ti < targets.size) {
        val amt = minOf(sourceLeft, targetLeft)
        if (amt > 0) result += Triple(sources[si], targets[ti], amt)
        sourceLeft -= amt
        targetLeft -= amt
        if (sourceLeft == 0) { si++; sourceLeft = fromShares.getOrElse(si) { 0 } }
        if (targetLeft == 0) { ti++; targetLeft = toShares.getOrElse(ti) { 0 } }
    }
    return result
}

/**
 * Pure even-split sharing (ADR 0028). Distributes [amount] across [targets] as evenly as possible;
 * a target that can't take its share (saturated, or capped) has its shortfall re-split among the
 * others. Returns per-target transfers in [targets] order; the sum is
 * `min(amount, total room, total cap)`, never negative, never exceeding any target's `room` or `cap`.
 */
fun shareEvenly(amount: Int, targets: List<EnergyTarget>): List<Int> {
    val result = IntArray(targets.size)
    if (amount <= 0 || targets.isEmpty()) return result.toList()

    // targets that can still receive; saturated ones drop out so leftovers re-split among the rest
    val pending = targets.indices.filter { targets[it].room > 0 && targets[it].cap > 0 }.toMutableList()
    var remaining = amount

    while (remaining > 0 && pending.isNotEmpty()) {
        val base = remaining / pending.size
        val extra = remaining % pending.size
        var progressed = false
        val stillPending = mutableListOf<Int>()

        pending.forEachIndexed { i, index ->
            val target = targets[index]
            val already = result[index]
            // even share, first `extra` pending get one more; never exceed room, cap or remaining
            val want = base + if (i < extra) 1 else 0
            val give = minOf(want, target.room - already, target.cap - already, remaining)
            if (give > 0) {
                result[index] += give
                remaining -= give
                progressed = true
            }
            if (result[index] < minOf(target.room, target.cap)) stillPending.add(index)
        }

        pending.clear()
        pending.addAll(stillPending)
        if (!progressed) break
    }

    return result.toList()
}
