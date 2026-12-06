package com.rileysu.rtech.battery

import com.rileysu.rtech.machine.MachineEnergy
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * A Battery's FE buffer (ADR 0011, Battery). Both accepts and gives energy on every face at its
 * tier's cable limit, so the network treats it as storage (ADR 0028); it never pushes. Wraps
 * [MachineEnergy] with equal insert/extract rate caps and reports every change through [onChanged]
 * so the block entity persists and invalidates capabilities.
 */
class BatteryEnergy(
    capacity: Int,
    /** Per-operation insert/extract cap, the tier's cable limit in FE/t (ADR 0011). */
    val rate: Int,
    onChanged: () -> Unit = {},
) : MachineEnergy(capacity, maxInsert = rate, maxExtract = rate, onChanged = onChanged) {

    override fun insert(amount: Int, transaction: TransactionContext): Int =
        super.insert(amount.coerceAtMost(rate), transaction)

    override fun extract(amount: Int, transaction: TransactionContext): Int =
        super.extract(amount.coerceAtMost(rate), transaction)
}