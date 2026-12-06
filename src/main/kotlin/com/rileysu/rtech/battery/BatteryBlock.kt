package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.phys.BlockHitResult

/**
 * A Battery block (ADR 0011, Battery): one block per [tier] in the `tier` blockstate, `facing`
 * front side. Stores surplus network energy and gives it back on shortfall (storage, never pushes);
 * keeps its energy as an item and through the craft-up recipe. Opens the shared Battery menu.
 */
class BatteryBlock(
    properties: BlockBehaviour.Properties,
    val tier: Tier,
    private val blockEntityType: Supplier<BlockEntityType<out BatteryBlockEntity>>,
) : BaseEntityBlock(properties) {

    init {
        registerDefaultState(
            stateDefinition.any()
                .setValue(TIER, tier)
                .setValue(FACING, net.minecraft.core.Direction.NORTH),
        )
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(TIER, FACING)
    }

    override fun getStateForPlacement(context: net.minecraft.world.item.context.BlockPlaceContext): BlockState {
        val itemTier = context.itemInHand.get(RTech.TIER) ?: tier
        return defaultBlockState()
            .setValue(TIER, itemTier)
            .setValue(FACING, context.horizontalDirection.opposite)
    }

    /** Opens the shared server-authoritative Battery menu on the server (spec #48). */
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            (level.getBlockEntity(pos) as? BatteryBlockEntity)?.let { player.openMenu(it) }
        }
        return InteractionResult.SUCCESS
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? =
        blockEntityType.get().create(pos, state)

    override fun <T : BlockEntity> getTicker(
        level: Level,
        state: BlockState,
        type: BlockEntityType<T>,
    ): BlockEntityTicker<T>? =
        if (level.isClientSide) null
        else createTickerHelper(type, blockEntityType.get()) { lvl, pos, st, be ->
            if (lvl is ServerLevel) be.serverTick(lvl, pos, st)
        }

    /** Re-clamps stored FE + recharges the charge slot after a blockstate change. */
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        if (level is ServerLevel && oldState.block == this && oldState != state) {
            (level.getBlockEntity(pos) as? BatteryBlockEntity)?.reclamp()
        }
    }

    companion object {
        /** `tier` blockstate; the Battery's tier (ADR 0014). */
        val TIER: EnumProperty<Tier> = EnumProperty.create("tier", Tier::class.java)

        /** `facing` blockstate; horizontal front side (ADR 0015). */
        val FACING: EnumProperty<net.minecraft.core.Direction> = BlockStateProperties.HORIZONTAL_FACING
    }
}