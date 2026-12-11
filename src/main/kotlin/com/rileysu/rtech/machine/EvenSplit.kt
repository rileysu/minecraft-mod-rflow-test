package com.rileysu.rtech.machine

/** Shares energy evenly over receivers that each accept a limited amount (ADR 0028). */
object EvenSplit {

    /**
     * What each receiver gets from [available], given how much each one [accepts]. Every receiver gets an
     * even share, what one cannot take is split again among the rest, and an indivisible remainder goes to
     * the earliest receivers. The result lines up with [accepts] and never gives a receiver more than it accepts.
     */
    fun share(available: Int, accepts: List<Int>): List<Int> {
        val given = MutableList(accepts.size) { 0 }
        var left = available
        var open = accepts.indices.filter { accepts[it] > 0 }
        while (left > 0 && open.isNotEmpty()) {
            val each = left / open.size
            val extra = left % open.size
            open.forEachIndexed { rank, index ->
                val take = minOf(accepts[index] - given[index], each + if (rank < extra) 1 else 0)
                given[index] += take
                left -= take
            }
            open = open.filter { given[it] < accepts[it] }
        }
        return given
    }
}
