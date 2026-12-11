package com.rileysu.rtech.energy

import com.rileysu.rtech.machine.energyScale
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.redstone.Orientation
import net.neoforged.neoforge.capabilities.Capabilities

/** What one face of a [CableBlock] joins to, as its blockstate holds it. */
enum class CableConnection : StringRepresentable {
    /** Nothing to join. */
    NONE,

    /** Another cable, of any tier. */
    CABLE,

    /** A block that exposes `Capabilities.Energy.BLOCK` on the touching face. */
    ENDPOINT,

    /** Switched off, so the face joins nothing until it is switched on again. */
    DISABLED;

    override fun getSerializedName(): String = name.lowercase()
}

/**
 * A plain cable of one [tier] with no block entity. Each face's [CableConnection] lives in the blockstate and
 * is worked out again when a neighbour changes. The cable carries energy for an [EnergyNetworks] of its level,
 * and its tier caps each connection to a non-cable block at [limit] FE per tick (ADR 0011, ADR 0028).
 */
class CableBlock(properties: Properties, val tier: Tier) : Block(properties) {

    /** FE per tick this cable lets through each connection to a block. */
    val limit: Int get() = limitOf(tier)

    init {
        registerDefaultState(CONNECTIONS.values.fold(stateDefinition.any()) { state, property -> state.setValue(property, CableConnection.NONE) })
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(*CONNECTIONS.values.toTypedArray())
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = connected(defaultBlockState(), context.level, context.clickedPos)

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        // Changing the state inside onPlace would stop the level notifying neighbours, so the faces are read on the next tick.
        level.scheduleTick(pos, this, 1)
        if (level is ServerLevel) EnergyNetworkEvents.networksOf(level).changed(pos)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        refresh(state, level, pos)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, movedByPiston: Boolean) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston)
        refresh(state, level, pos)
    }

    /** Reads the faces again and tells the level's networks the cable changed. */
    private fun refresh(state: BlockState, level: Level, pos: BlockPos) {
        if (level !is ServerLevel) return
        val updated = connected(state, level, pos)
        if (updated != state) level.setBlock(pos, updated, UPDATE_CLIENTS)
        EnergyNetworkEvents.networksOf(level).changed(pos)
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston)
        EnergyNetworkEvents.networksOf(level).changed(pos)
    }

    /**
     * Switches the connection on [face] off, or back on to whatever the neighbour offers, and tells the level's
     * networks. A disabled face joins no cable and reaches no endpoint.
     */
    fun toggle(state: BlockState, level: ServerLevel, pos: BlockPos, face: Direction) {
        val property = CONNECTIONS.getValue(face)
        val toggled = if (state.getValue(property) == CableConnection.DISABLED) {
            state.setValue(property, connectionTo(level, pos.relative(face), face.opposite))
        } else {
            state.setValue(property, CableConnection.DISABLED)
        }
        level.setBlock(pos, toggled, UPDATE_ALL)
        EnergyNetworkEvents.networksOf(level).changed(pos)
    }

    /** [state] with each face re-read from its neighbour; a [CableConnection.DISABLED] face stays disabled. */
    private fun connected(state: BlockState, level: Level, pos: BlockPos): BlockState =
        Direction.entries.fold(state) { current, face ->
            val property = CONNECTIONS.getValue(face)
            if (current.getValue(property) == CableConnection.DISABLED) {
                current
            } else {
                current.setValue(property, connectionTo(level, pos.relative(face), face.opposite))
            }
        }

    private fun connectionTo(level: Level, neighbour: BlockPos, face: Direction): CableConnection = when {
        level.getBlockState(neighbour).block is CableBlock -> CableConnection.CABLE
        level.getCapability(Capabilities.Energy.BLOCK, neighbour, face) != null -> CableConnection.ENDPOINT
        else -> CableConnection.NONE
    }

    companion object {
        /** The blockstate property of each face. */
        val CONNECTIONS: Map<Direction, EnumProperty<CableConnection>> =
            Direction.entries.associateWith { EnumProperty.create(it.serializedName, CableConnection::class.java) }

        /** FE per tick a tier's cable lets through each connection to a block: 128 for Bronze, 512 for Steel (ADR 0011). */
        fun limitOf(tier: Tier): Int = TIER_ONE_LIMIT * tier.energyScale()

        private const val TIER_ONE_LIMIT = 128
    }
}
