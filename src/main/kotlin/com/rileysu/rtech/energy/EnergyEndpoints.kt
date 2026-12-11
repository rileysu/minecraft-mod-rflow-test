package com.rileysu.rtech.energy

import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * An `EnergyHandler` a network touches, with what [NetworkSharing] sees of it. [spend] counts FE moved through
 * the connection against its per tick cap, inside the given transaction.
 */
internal class EnergyConnection(
    val handler: EnergyHandler,
    val endpoint: EnergyEndpoint,
    val spend: (Int, TransactionContext) -> Unit,
)

/** Reads a block's `EnergyHandler` as an [EnergyEndpoint] and moves energy between two of them. */
internal object EnergyEndpoints {

    /**
     * What [handler] is to a network whose connection has [cap], or `null` when it can neither give nor take now.
     * A block that both gives and takes at some point is storage even when it is full or empty, so a full Battery
     * is not a provider. Every probe is rolled back, nested in [parent] when there is one.
     */
    fun read(
        handler: EnergyHandler,
        cap: Int,
        parent: TransactionContext?,
        spend: (Int, TransactionContext) -> Unit,
    ): EnergyConnection? {
        val room = rolledBack(parent) { handler.insert(Int.MAX_VALUE, it) }
        val available = rolledBack(parent) { handler.extract(Int.MAX_VALUE, it) }
        val endpoint = when {
            room > 0 && available > 0 -> EnergyEndpoint.Storage(room, available, cap)
            available > 0 ->
                if (rolledBack(parent) { handler.extract(Int.MAX_VALUE, it); handler.insert(1, it) > 0 }) {
                    EnergyEndpoint.Storage(room, available, cap)
                } else {
                    EnergyEndpoint.Provider(available, cap)
                }
            room > 0 ->
                if (rolledBack(parent) { handler.insert(Int.MAX_VALUE, it); handler.extract(1, it) > 0 }) {
                    EnergyEndpoint.Storage(room, available, cap)
                } else {
                    EnergyEndpoint.Consumer(room, cap)
                }
            else -> return null
        }
        return EnergyConnection(handler, endpoint, spend)
    }

    /** Moves up to [amount] FE from [from] to [to] in one transaction, as much as both allow, and returns what moved. */
    fun move(from: EnergyConnection, to: EnergyConnection, amount: Int): Int =
        Transaction.openRoot().use { transaction ->
            val moved = Transaction.open(transaction).use { probe -> to.handler.insert(from.handler.extract(amount, probe), probe) }
            if (moved > 0) {
                from.handler.extract(moved, transaction)
                to.handler.insert(moved, transaction)
                from.spend(moved, transaction)
                to.spend(moved, transaction)
                transaction.commit()
            }
            moved
        }

    private fun <R> rolledBack(parent: TransactionContext?, probe: (TransactionContext) -> R): R =
        (if (parent == null) Transaction.openRoot() else Transaction.open(parent)).use(probe)
}
