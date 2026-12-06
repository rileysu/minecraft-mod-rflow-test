package com.rileysu.rtech.machine

/**
 * One target of a push, as ADR 0028's sharing sees it: [room] it can still accept, [cap] the most
 * one connection may carry in a tick. Both non-negative.
 */
data class EnergyTarget(val room: Int, val cap: Int = Int.MAX_VALUE)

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
