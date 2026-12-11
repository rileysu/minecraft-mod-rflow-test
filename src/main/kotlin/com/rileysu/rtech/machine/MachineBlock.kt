package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.material.Tier
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.ItemStack
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.Containers
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty

/**
 * The block of one [Machine] at every tier in its range (ADR 0014): its tier lives in the [TIER] blockstate
 * and its front in [FACING]. [blockEntityType] is the machine's block entity, which does all its work.
 */
class MachineBlock(
    properties: Properties,
    val machine: Machine,
    private val blockEntityType: Supplier<out BlockEntityType<out MachineBlockEntity>>,
) : BaseEntityBlock(properties) {

    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIER, machine.tiers.start.number))
    }

    /** The translation key of this machine's name at [tier], eg `Bronze Combustion Generator`. */
    fun nameKey(tier: Tier): String = "$descriptionId.tier_${tier.number}"

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? = blockEntityType.get().create(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level is ServerLevel && type === blockEntityType.get()) {
            BlockEntityTicker { world, _, _, entity -> (entity as MachineBlockEntity).tick(world as ServerLevel) }
        } else {
            null
        }

    /** Faces the player and takes the tier of the item, kept within the machine's tier range. */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val tier = context.itemInHand.getOrDefault(RTechComponents.TIER.get(), machine.tiers.start)
        return defaultBlockState()
            .setValue(FACING, context.horizontalDirection.opposite)
            .setValue(TIER, tier.coerceIn(machine.tiers.start, machine.tiers.endInclusive).number)
    }

    /** Passes to the item's own `useOn` when it is made for machines, and otherwise falls through to the screen. */
    override fun useItemOn(
        stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hitResult: BlockHitResult,
    ): InteractionResult =
        if (stack.item is UsedOnMachines) InteractionResult.PASS else super.useItemOn(stack, state, level, pos, player, hand, hitResult)

    /** Opens the machine's screen for the player on the server. */
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? MachineBlockEntity)?.let { player.openMenu(it, pos) }
        return InteractionResult.SUCCESS
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        Containers.updateNeighboursAfterDestroy(state, level, pos)
    }

    override fun rotate(state: BlockState, rotation: Rotation): BlockState =
        state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    override fun mirror(state: BlockState, mirror: Mirror): BlockState = state.rotate(mirror.getRotation(state.getValue(FACING)))

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, TIER)
    }

    companion object {
        /** The side with the machine's front texture. */
        val FACING: EnumProperty<Direction> = HorizontalDirectionalBlock.FACING

        /** The machine's [Tier] number, 1 to 5; a machine only uses the tiers in its [Machine.tiers]. */
        val TIER: IntegerProperty = IntegerProperty.create("tier", Tier.ONE.number, Tier.FIVE.number)
    }
}
