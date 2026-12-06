package com.rileysu.rtech.cable

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * Every cable exposes one [EnergyHandler] on every face (ADR 0028). The cable holds no energy:
 * **insert** caps the amount at this cable's tier limit and passes it straight to the network's
 * consumers, then storage, inside the caller's `Transaction`; **extract** gives nothing. Holds
 * no state; resolves its [EnergyNetwork] live.
 */
class CableEnergy(
    private val level: Level,
    private val pos: BlockPos,
    private val tierLimit: Int,
) : EnergyHandler {

    override fun insert(amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0 || level !is ServerLevel) return 0
        // the cable-to-block connection cap for this cable's tier bounds energy into the cable
        val effective = minOf(amount, tierLimit)
        val network = CableNetworks.networkAt(level, pos) ?: return 0
        return network.insertInto(effective, transaction)
    }

    override fun extract(amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        return 0
    }

    /** Cables hold no energy. */
    override fun getAmountAsLong(): Long = 0L

    /** Nothing is stored; capacity is the per-connection tier limit. */
    override fun getCapacityAsLong(): Long = tierLimit.toLong()
}
