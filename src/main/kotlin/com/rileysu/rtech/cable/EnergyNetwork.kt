package com.rileysu.rtech.cable

import com.rileysu.rtech.machine.EnergyTarget
import com.rileysu.rtech.machine.EndpointRole
import com.rileysu.rtech.machine.SharingEndpoint
import com.rileysu.rtech.machine.shareEnergy
import com.rileysu.rtech.machine.shareEvenly
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/** One link between a cable and a non-cable energy block on [direction] from [cable], [cap] FE/t. */
data class NetworkConnection(val cable: BlockPos, val direction: Direction, val block: BlockPos, val cap: Int)

/** One non-cable block a network touches, grouped across its connections. */
data class NetworkEndpoint(
    val block: BlockPos,
    /** The handler for one connected face. */
    val handler: EnergyHandler,
    /** Role by what it can do; probed live. */
    val role: EndpointRole,
    /** Total per-tick in/out cap: the sum of its connection caps; links between cables have no cap. */
    val cap: Int,
    /** FE it can still accept this call; probed live. */
    val room: Int,
    /** FE it can still give this call; probed live. */
    val available: Int,
)

/**
 * An Energy network (ADR 0011, ADR 0028): connected cables of any tier plus the blocks they
 * touch. Holds no energy, saves nothing. Each tick sorts touched blocks into providers,
 * consumers and storage and applies [shareEnergy]; each cable-to-block connection is capped by
 * that cable's tier; links between cables have no cap. Energy moves inside one transaction.
 */
class EnergyNetwork(val level: ServerLevel, val cables: Set<BlockPos>) {

    /** Whether [pos] is a cable in this network. */
    fun contains(pos: BlockPos): Boolean = pos in cables

    /** Cable-to-block links, read live from blockstates; cable-to-cable links are not endpoints. */
    fun connections(): List<NetworkConnection> {
        val result = mutableListOf<NetworkConnection>()
        for (cable in cables) {
            val cableState = level.getBlockState(cable)
            val cableBlock = cableState.block as? CableBlock ?: continue
            val cap = cableBlock.tier.connectionLimit
            for (direction in Direction.entries) {
                val property = CableConnection.property(direction)
                if (cableState.getValue(property) != CableConnection.ENDPOINT) continue
                val blockPos = cable.relative(direction)
                if (level.getBlockState(blockPos).block is CableBlock) continue
                result += NetworkConnection(cable, direction, blockPos, cap)
            }
        }
        return result
    }

    /** Every touched non-cable energy block, role/room/available probed live inside [transaction]. */
    fun endpoints(transaction: TransactionContext): List<NetworkEndpoint> {
        val byBlock = connections().groupBy(NetworkConnection::block)
        val result = mutableListOf<NetworkEndpoint>()
        for ((blockPos, conns) in byBlock) {
            val handler = handlerFor(blockPos, conns) ?: continue
            val cap = conns.sumOf(NetworkConnection::cap)
            val room = probeRoom(handler, transaction)
            val available = probeAvailable(handler, transaction)
            val role = when {
                room > 0 && available > 0 -> EndpointRole.STORAGE
                room > 0 -> EndpointRole.CONSUMER
                available > 0 -> EndpointRole.PROVIDER
                else -> continue
            }
            // per-endpoint cap can't exceed what the handler itself will accept/give in one call
            result += NetworkEndpoint(blockPos, handler, role, cap, room, available)
        }
        return result
    }

    /** The handler for a block on one of its connected faces. */
    private fun handlerFor(blockPos: BlockPos, conns: List<NetworkConnection>): EnergyHandler? {
        val blockState = level.getBlockState(blockPos)
        if (blockState.block is CableBlock) return null
        for (conn in conns) {
            // face of the block touching the cable
            val side = conn.direction.opposite
            val handler = level.getCapability(Capabilities.Energy.BLOCK, blockPos, blockState, level.getBlockEntity(blockPos), side)
            if (handler != null) return handler
        }
        return null
    }

    /** One server tick: share provider energy, surplus and shortfall by role in one transaction. */
    fun tick() {
        Transaction.openRoot().use { transaction ->
            val endpoints = endpoints(transaction)
            if (endpoints.isNotEmpty()) {
                val sharing = endpoints.map { e ->
                    SharingEndpoint(e.role, room = e.room, available = e.available, cap = e.cap)
                }
                val handlers = endpoints.map(NetworkEndpoint::handler)
                for (transfer in shareEnergy(sharing)) {
                    EnergyHandlerUtil.move(handlers[transfer.from], handlers[transfer.to], transfer.amount, transaction)
                }
            }
            transaction.commit()
        }
    }

    /**
     * Cable `insert` (ADR 0028): passes [amount] FE into this network's **consumers first, then
     * storage**, evenly with re-split leftovers, inside the caller's [transaction]; returns FE
     * actually passed on. Providers are never targets; storage never feeds storage here.
     */
    fun insertInto(amount: Int, transaction: TransactionContext): Int {
        if (amount <= 0) return 0
        val endpoints = endpoints(transaction)
        val consumers = endpoints.filter { it.role == EndpointRole.CONSUMER }
        val storage = endpoints.filter { it.role == EndpointRole.STORAGE }
        var moved = 0
        // consumers first, evenly, re-split leftovers; then storage
        moved += insertEvenly(amount - moved, consumers, transaction)
        moved += insertEvenly(amount - moved, storage, transaction)
        return moved
    }

    /** Inserts up to [amount] FE evenly across [targets] inside [transaction]; returns moved. */
    private fun insertEvenly(amount: Int, targets: List<NetworkEndpoint>, transaction: TransactionContext): Int {
        if (amount <= 0 || targets.isEmpty()) return 0
        // measure room in throwaway children, then split evenly, re-splitting leftovers
        val rooms = targets.map { probeRoom(it.handler, transaction) }
        val recipients = targets.indices.filter { rooms[it] > 0 && targets[it].cap > 0 }
        if (recipients.isEmpty()) return 0
        val shares = shareEvenly(
            amount,
            recipients.map { EnergyTarget(rooms[it], targets[it].cap) },
        )
        var moved = 0
        recipients.forEachIndexed { index, target ->
            val share = shares[index]
            if (share > 0) moved += targets[target].handler.insert(share, transaction)
        }
        return moved
    }

    /** FE [handler] would accept right now; probed in a throwaway child transaction. */
    private fun probeRoom(handler: EnergyHandler, parent: TransactionContext): Int {
        Transaction.open(parent).use { probe -> return handler.insert(Int.MAX_VALUE, probe) }
    }

    /** FE [handler] would give right now; probed in a throwaway child transaction. */
    private fun probeAvailable(handler: EnergyHandler, parent: TransactionContext): Int {
        Transaction.open(parent).use { probe -> return handler.extract(Int.MAX_VALUE, probe) }
    }
}
