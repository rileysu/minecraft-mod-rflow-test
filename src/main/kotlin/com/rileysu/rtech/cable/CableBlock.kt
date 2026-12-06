package com.rileysu.rtech.cable

import com.rileysu.rtech.wrench.WrenchItem
import com.rileysu.rtech.wrench.toggleConnection
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.phys.BlockHitResult
import net.neoforged.neoforge.capabilities.Capabilities

/**
 * A cable (ADR 0028): a plain block, no block entity. Each face's [CableConnection] lives in
 * the blockstate as `north`/`east`/`south`/`west`/`up`/`down`, recomputed when a neighbour
 * changes. Connects to other cables of any [CableTier] and to any adjacent block exposing
 * [Capabilities.Energy.BLOCK] on that face; a [CableConnection.DISABLED] face never connects.
 * Energy is held nowhere; [CableNetworks] rebuilds networks from blocks.
 */
class CableBlock(properties: BlockBehaviour.Properties, val tier: CableTier) : Block(properties) {

    init {
        var state = stateDefinition.any()
        for (property in CableConnection.ALL) state = state.setValue(property, CableConnection.NONE)
        registerDefaultState(state)
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        for (property in CableConnection.ALL) builder.add(property)
    }

    /** Newly placed cables connect immediately. */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()

    /**
     * Using the Wrench on a face (ADR 0028, Wrench): **runs on the server**, toggles that one
     * [direction] face between connected and disabled, then rebuilds networks. A disabled face
     * neither links cables nor reaches an endpoint until toggled back.
     */
    override fun useItemOn(
        stack: ItemStack,
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hand: InteractionHand,
        hitResult: BlockHitResult,
    ): InteractionResult {
        if (stack.item !is WrenchItem) return InteractionResult.PASS
        // prediction on the client mirrors the server; the mutation itself runs only on the server
        if (level.isClientSide) return InteractionResult.CONSUME
        val toggled = toggleConnection(state, hitResult.direction)
        level.setBlock(pos, toggled, Block.UPDATE_ALL)
        if (level is ServerLevel) CableNetworks.onCableChanged(level, pos)
        return InteractionResult.CONSUME
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        if (level.isClientSide) return
        recomputeConnections(level, pos)
        if (level is ServerLevel) CableNetworks.onCableChanged(level, pos)
    }

    /** A neighbour (cable or not) changed; recompute every face and rebuild networks. */
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, neighborBlock: Block, orientation: Orientation?, movedByPiston: Boolean) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston)
        if (level.isClientSide) return
        recomputeConnections(level, pos)
        if (level is ServerLevel) CableNetworks.onCableChanged(level, pos)
    }

    /** This cable was removed; its neighbours' faces revert on their own recompute; rebuild networks. */
    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston)
        CableNetworks.onCableRemoved(level, pos)
    }

    /** Recomputes all six faces from current neighbours; sets the blockstate once if anything changed. */
    fun recomputeConnections(level: Level, pos: BlockPos) {
        val current = level.getBlockState(pos)
        if (current.block !== this) return
        var state = current
        for (direction in Direction.entries) state = recomputeFace(level, pos, direction, state)
        if (state != current) level.setBlock(pos, state, Block.UPDATE_ALL)
    }

    /** Recomputes one face; a disabled face stays disabled. */
    fun recomputeFace(level: Level, pos: BlockPos, direction: Direction, state: BlockState): BlockState {
        val property = CableConnection.property(direction)
        if (state.getValue(property) == CableConnection.DISABLED) return state
        val neighbourPos = pos.relative(direction)
        val neighbourState = level.getBlockState(neighbourPos)
        val connection = when {
            // another cable, any tier, links unless its facing side back is disabled
            neighbourState.block is CableBlock &&
                neighbourState.connection(direction.opposite) != CableConnection.DISABLED -> CableConnection.CABLE
            // any adjacent block exposing energy on that face
            level.getCapability(Capabilities.Energy.BLOCK, neighbourPos, direction.opposite) != null -> CableConnection.ENDPOINT
            else -> CableConnection.NONE
        }
        return state.setValue(property, connection)
    }
}
