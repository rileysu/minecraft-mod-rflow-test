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

/**
 * An `EnergyHandler` that limits what a call moves, such as per tick. A network classifies a block as provider,
 * consumer or storage from the [unlimited] handler, so that a spent limit does not change what the block is.
 */
interface LimitedEnergyHandler : EnergyHandler {
    /** The same energy without the limit. */
    val unlimited: EnergyHandler
}

/** Reads a block's `EnergyHandler` as an [EnergyEndpoint] and moves energy between two of them. */
internal object EnergyEndpoints {

    /**
     * What [handler] is to a network whose connection has [cap], or `null` when it can neither give nor take now.
     * The amounts are what it allows now, but the role does not depend on the tick: a block that both gives and
     * takes at some point is storage even when it is full, empty or out of per tick budget, so such a Battery is
     * never a provider. Every probe is rolled back, nested in [parent] when there is one.
     */
    fun read(
        handler: EnergyHandler,
        cap: Int,
        parent: TransactionContext?,
        spend: (Int, TransactionContext) -> Unit,
    ): EnergyConnection? {
        val room = rolledBack(parent) { handler.insert(Int.MAX_VALUE, it) }
        val available = rolledBack(parent) { handler.extract(Int.MAX_VALUE, it) }
        if (room == 0 && available == 0) return null
        val endpoint = when {
            isStorage((handler as? LimitedEnergyHandler)?.unlimited ?: handler, parent) -> EnergyEndpoint.Storage(room, available, cap)
            available > 0 -> EnergyEndpoint.Provider(available, cap)
            else -> EnergyEndpoint.Consumer(room, cap)
        }
        return EnergyConnection(handler, endpoint, spend)
    }

    /** Whether [handler] can both give and take, whatever it holds now: giving frees room and taking makes something to give. */
    private fun isStorage(handler: EnergyHandler, parent: TransactionContext?): Boolean =
        rolledBack(parent) { handler.extract(Int.MAX_VALUE, it) > 0 && handler.insert(1, it) > 0 } ||
            rolledBack(parent) { handler.insert(Int.MAX_VALUE, it) > 0 && handler.extract(1, it) > 0 }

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
