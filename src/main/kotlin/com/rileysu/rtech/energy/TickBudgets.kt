package com.rileysu.rtech.energy

import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * FE moved so far this tick through each connection, named by a [K], so that a limit in FE per tick holds
 * across every call of the tick and not just within one. [clock] says which tick it is, and a new tick starts
 * every connection at 0. [spend] is part of the caller's transaction, so energy that is rolled back is not counted.
 */
class TickBudgets<K : Any>(private val clock: () -> Long) : SnapshotJournal<TickBudgets.Spent<K>>() {

    /** What was moved in tick [tick], by connection. */
    data class Spent<K>(val tick: Long, val used: Map<K, Int>)

    private var spent = Spent<K>(Long.MIN_VALUE, emptyMap())

    /** FE [key] may still move this tick under [limit]. */
    fun remaining(key: K, limit: Int): Int = (limit - (usedNow()[key] ?: 0)).coerceAtLeast(0)

    /** Counts [amount] FE as moved through [key] this tick, inside [transaction]. */
    fun spend(key: K, amount: Int, transaction: TransactionContext) {
        if (amount <= 0) return
        updateSnapshots(transaction)
        val used = usedNow()
        spent = Spent(clock(), used + (key to (used[key] ?: 0) + amount))
    }

    private fun usedNow(): Map<K, Int> = if (spent.tick == clock()) spent.used else emptyMap()

    override fun createSnapshot(): Spent<K> = spent

    override fun revertToSnapshot(snapshot: Spent<K>) {
        spent = snapshot
    }
}
