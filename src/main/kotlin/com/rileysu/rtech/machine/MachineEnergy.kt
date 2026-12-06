package com.rileysu.rtech.machine

import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * A machine's FE buffer (ADR 0008, ADR 0011, ADR 0026). Wraps [SimpleEnergyHandler], reporting
 * every change through [onChanged] so the block entity can persist and invalidate capabilities,
 * and letting [updateCapacity] rescale the buffer when the machine's tier changes in place.
 */
open class MachineEnergy(
    capacity: Int,
    maxInsert: Int = capacity,
    maxExtract: Int = capacity,
    private val onChanged: () -> Unit = {},
) : SimpleEnergyHandler(capacity, maxInsert, maxExtract) {

    /** The current stored FE; read-only view, mutation goes through [insert]/[extract]/[set]/[spend]. */
    val amount: Int get() = energy

    /** The buffer size; rescaled on tier change (ADR 0026). */
    val buffer: Int get() = capacity

    /** Whether the buffer is full; a full generator pauses without burning fuel (ADR 0011). */
    val isFull: Boolean get() = energy >= capacity

    override fun onEnergyChanged(previousAmount: Int) {
        onChanged()
    }

    /** Directly removes [amount] FE from internal use (smelting, burning); clamps at empty, never below. */
    fun spend(amount: Int) {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0) return
        set((energy - amount).coerceAtLeast(0))
    }

    /** Directly adds [amount] FE from internal use (generation); clamps at capacity, never above. */
    fun produce(amount: Int) {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0) return
        set((energy + amount).coerceAtMost(capacity))
    }

    /** Rescales the buffer to [newCapacity], keeping stored FE clamped to it. */
    fun updateCapacity(newCapacity: Int) {
        TransferPreconditions.checkNonNegative(newCapacity)
        if (capacity == newCapacity) return
        capacity = newCapacity
        if (energy > capacity) set(capacity) else onChanged()
    }
}

/** A Generator's buffer: energy can be taken out but never pushed in; generators never accept energy (ADR 0008). */
class GeneratorEnergy(capacity: Int, onChanged: () -> Unit = {}) :
    MachineEnergy(capacity, maxInsert = 0, maxExtract = capacity, onChanged = onChanged) {

    override fun insert(amount: Int, transaction: TransactionContext): Int = 0
}

/** A consuming machine's buffer: energy can be pushed in on any face but never taken out (ADR 0008). */
class ConsumerEnergy(capacity: Int, onChanged: () -> Unit = {}) :
    MachineEnergy(capacity, maxInsert = capacity, maxExtract = 0, onChanged = onChanged) {

    override fun extract(amount: Int, transaction: TransactionContext): Int = 0
}
