package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.wrench.Wrench
import com.rileysu.rtech.wrench.WrenchItem
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.level.BlockGetter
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

/**
 * Shared machine block (ADR 0014, ADR 0015): one block per [machine]; current tier in [TIER]
 * `tier` blockstate, front side in [FACING] `facing`. `tier` is restored from the `rtech:tier`
 * item component on placement; `facing` is set to the placer's horizontal direction, opposite.
 */
abstract class MachineBlock(
    properties: BlockBehaviour.Properties,
    val machine: Machine,
    private val blockEntityType: Supplier<BlockEntityType<out MachineBlockEntity>>,
) : BaseEntityBlock(properties) {

    init {
        registerDefaultState(
            stateDefinition.any()
                .setValue(TIER, machine.firstTier)
                .setValue(FACING, Direction.NORTH),
        )
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(TIER, FACING)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val tier = context.itemInHand.get(RTech.TIER) ?: machine.firstTier
        val clamped = if (machine.allows(tier)) tier else machine.firstTier
        return defaultBlockState()
            .setValue(TIER, clamped)
            .setValue(FACING, context.horizontalDirection.opposite)
    }

    /** Opens the shared server-authoritative machine menu on the server (spec #48). */
    protected override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            (level.getBlockEntity(pos) as? MachineBlockEntity)?.let { player.openMenu(it) }
        }
        return InteractionResult.SUCCESS
    }

    /** Sets the block's `tier`, clamped to [Machine.tiers]; tier changes keep contents and energy. */
    fun withTier(state: BlockState, tier: Tier): BlockState =
        state.setValue(TIER, if (machine.allows(tier)) tier else state.getValue(TIER))

    /**
     * Using an [UpgradeKitItem] on the machine (ADR 0014): **runs on the server**, and only when
     * the kit's tier is exactly one above the machine's and within its tier range
     * ([Machine.canRaise]); it **uses up the kit**, **raises the `tier` blockstate**, and keeps
     * the machine's contents and energy (the block entity is untouched; energy re-clamps to the
     * new buffer in [onPlace]). Refused kits change nothing.
     */
    protected override fun useItemOn(
        stack: ItemStack,
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hand: InteractionHand,
        hitResult: BlockHitResult,
    ): InteractionResult {
        // the Wrench rotates the machine's `facing` one step clockwise on the server (ADR 0015, Wrench)
        if (stack.item is WrenchItem) {
            if (level.isClientSide) return InteractionResult.CONSUME
            level.setBlock(pos, Wrench.rotateMachine(state), Block.UPDATE_ALL)
            (level.getBlockEntity(pos) as? MachineBlockEntity)?.setChanged()
            return InteractionResult.CONSUME
        }
        val kit = stack.item as? UpgradeKitItem ?: return InteractionResult.PASS
        if (!machine.canRaise(state.getValue(TIER), kit.tier)) return InteractionResult.FAIL
        // prediction on the client mirrors the server; the mutation itself runs only on the server
        if (level.isClientSide) return InteractionResult.CONSUME
        level.setBlock(pos, withTier(state, kit.tier), Block.UPDATE_ALL)
        (level.getBlockEntity(pos) as? MachineBlockEntity)?.setChanged()
        stack.shrink(1)
        return InteractionResult.CONSUME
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

    /** Reclaims energy headroom etc. after any blockstate change. */
    protected override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        if (level is ServerLevel && oldState.block == this && oldState != state) {
            (level.getBlockEntity(pos) as? MachineBlockEntity)?.reclampEnergy()
        }
    }

    companion object {
        /** `tier` blockstate; the current tier (ADR 0014). */
        val TIER: EnumProperty<Tier> = EnumProperty.create("tier", Tier::class.java)

        /** `facing` blockstate; horizontal front side (ADR 0015). */
        val FACING: EnumProperty<Direction> = BlockStateProperties.HORIZONTAL_FACING
    }
}
