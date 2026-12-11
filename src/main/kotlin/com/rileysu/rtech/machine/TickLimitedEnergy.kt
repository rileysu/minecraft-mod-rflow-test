package com.rileysu.rtech.machine

import com.rileysu.rtech.energy.TickBudgets
import net.minecraft.core.Direction
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/** One way energy goes through a face of a block: in or out, on [side], where `null` is no face. */
data class BatteryPort(val side: Direction?, val inserting: Boolean)

/**
 * The `EnergyHandler` of one [side] of a block: [delegate] limited to [limit] FE per tick in each direction,
 * counted over every call of the tick in [budgets].
 */
class TickLimitedEnergy(
    private val delegate: EnergyHandler,
    private val budgets: TickBudgets<BatteryPort>,
    side: Direction?,
    private val limit: () -> Int,
) : EnergyHandler {
    private val inPort = BatteryPort(side, inserting = true)
    private val outPort = BatteryPort(side, inserting = false)

    override fun getAmountAsLong(): Long = delegate.amountAsLong

    override fun getCapacityAsLong(): Long = delegate.capacityAsLong

    override fun insert(amount: Int, transaction: TransactionContext): Int {
        val allowed = minOf(amount, budgets.remaining(inPort, limit()))
        return delegate.insert(allowed, transaction).also { budgets.spend(inPort, it, transaction) }
    }

    override fun extract(amount: Int, transaction: TransactionContext): Int {
        val allowed = minOf(amount, budgets.remaining(outPort, limit()))
        return delegate.extract(allowed, transaction).also { budgets.spend(outPort, it, transaction) }
    }
}
