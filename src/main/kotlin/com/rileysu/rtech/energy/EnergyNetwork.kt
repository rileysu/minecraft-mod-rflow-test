package com.rileysu.rtech.energy

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * One set of connected [CableBlock]s of any tier, with the blocks they touch (ADR 0028). It holds no energy: each
 * tick it reads what it touches fresh from the world and moves energy between those blocks.
 */
class EnergyNetwork internal constructor(private val level: ServerLevel, val cables: Set<BlockPos>) {

    /** Moves one tick of energy between the blocks the network touches. */
    internal fun tick() {
        val connections = connections(parent = null)
        NetworkSharing.share(connections.map { it.endpoint }).forEach {
            EnergyEndpoints.move(connections[it.from].handler, connections[it.to].handler, it.amount)
        }
    }

    /**
     * Passes up to [amount] FE from a caller outside the network to its consumers and then its storage, inside
     * the caller's [transaction], and returns what went in. Nothing comes out of the network's own blocks.
     */
    internal fun insert(amount: Int, transaction: TransactionContext): Int {
        val takers = connections(parent = transaction).filter { it.endpoint !is EnergyEndpoint.Provider }
        val source = EnergyEndpoint.Provider(amount, cap = Int.MAX_VALUE)
        return NetworkSharing.share(listOf(source) + takers.map { it.endpoint })
            .filter { it.from == 0 }
            .sumOf { takers[it.to - 1].handler.insert(it.amount, transaction) }
    }

    /** Each endpoint face of each cable, capped by that cable's tier. */
    private fun connections(parent: TransactionContext?): List<EnergyConnection> = cables.flatMap { cablePos ->
        val state = level.getBlockState(cablePos)
        val cable = state.block as? CableBlock ?: return@flatMap emptyList()
        Direction.entries.mapNotNull { face ->
            if (state.getValue(CableBlock.CONNECTIONS.getValue(face)) != CableConnection.ENDPOINT) return@mapNotNull null
            level.getCapability(Capabilities.Energy.BLOCK, cablePos.relative(face), face.opposite)
                ?.let { EnergyEndpoints.read(it, cable.limit, parent) }
        }
    }
}
