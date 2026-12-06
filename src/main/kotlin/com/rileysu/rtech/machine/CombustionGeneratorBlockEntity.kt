package com.rileysu.rtech.machine

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Containers
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CookingFuel
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams
import java.util.Optional

/**
 * Tier-1 Combustion Generator (ADR 0011). Burns any item with a furnace burn time; while burning
 * produces `output FE/t` into a tier-scaled buffer; **pauses without burning fuel while its buffer
 * is full**. Each tick pushes output evenly into every adjacent energy handler and never accepts
 * energy. Input on top, output on bottom; energy on any face. Item input slot [INPUT_SLOT].
 */
class CombustionGeneratorBlockEntity(
    type: BlockEntityType<out MachineBlockEntity>,
    pos: BlockPos,
    state: BlockState,
) : MachineBlockEntity(type, pos, state, Machine.COMBUSTION_GENERATOR, slotCount = SLOTS, inputSlot = INPUT_SLOT, outputSlot = OUTPUT_SLOT) {

    /** This generator's buffer; energy out, never in. */
    override val energy: GeneratorEnergy =
        GeneratorEnergy(MachineStats.buffer(tier)) { setChanged(); invalidateCapabilities() }

    /** Ticks of fuel burn remaining on the current fuel item; persisted. */
    var burnRemaining: Int = 0
        private set

    /** Total ticks of the current fuel item; persisted (for progress displays). */
    var burnTotal: Int = 0
        private set

    /** Whether fuel is currently burning. */
    val isBurning: Boolean get() = burnRemaining > 0

    // ---- shared machine screen sync (spec #48) -----------------------------------

    /** Burn progress of the current fuel item; the shared progress arrow + flame read this. */
    override val progress: Int get() = burnTotal - burnRemaining
    override val maxProgress: Int get() = burnTotal
    override val litProgress: Int get() = burnRemaining
    override val litTotal: Int get() = burnTotal
    override val isLit: Boolean get() = isBurning

    override fun energyCapacity(): Int = MachineStats.buffer(tier)

    /** Output FE/t at this tier (ADR 0011: tier-1 20, ×4 per tier). */
    val outputRate: Int get() = MachineStats.scaleFour(MachineStats.GENERATOR_OUTPUT_TIER_ONE, tier)

    /** Burn speed multiplier; tier-2 burns 4× faster (ADR 0011). */
    val burnSpeed: Int get() = MachineStats.scaleFour(1, tier)

    /** Fuel slot; any item with a furnace burn time. */
    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean =
        slot == inputSlot && stack.has(DataComponents.COOKING_FUEL)

    override fun tick(level: ServerLevel, pos: BlockPos, state: BlockState) {
        val rate = outputRate

        // pause without burning fuel while the buffer is full
        if (!energy.isFull) {
            if (burnRemaining <= 0) tryIgnite(level)
            if (burnRemaining > 0) {
                burnRemaining = (burnRemaining - burnSpeed).coerceAtLeast(0)
                energy.produce(rate)
                setChanged()
            }
        }

        // push output evenly into every adjacent energy handler, then spend what moved
        val pushed = pushEnergy(level, pos, minOf(rate, energy.amount))
        if (pushed > 0) energy.spend(pushed)
    }

    /** Consumes one fuel item if it has positive burn time and the buffer isn't full; starts burning. */
    private fun tryIgnite(level: ServerLevel) {
        val fuelSlot = items[inputSlot]
        if (fuelSlot.isEmpty) return
        val burnTime = burnTimeOf(level, fuelSlot)
        if (burnTime <= 0) return

        val remainder = fuelSlot.craftingRemainder
        fuelSlot.shrink(1)
        if (fuelSlot.isEmpty) {
            items[inputSlot] = remainder?.create() ?: ItemStack.EMPTY
        } else if (remainder != null) {
            // no room for remainder in the consumed slot; pop it like vanilla
            Containers.dropItemStack(level, blockPos.x.toDouble(), blockPos.y.toDouble(), blockPos.z.toDouble(), remainder.create())
        }
        burnRemaining = burnTime
        burnTotal = burnTime
        setChanged()
    }

    /** Vanilla furnace burn-time resolution for [stack] (any item with a `minecraft:cooking_fuel`). */
    fun burnTimeOf(level: ServerLevel, stack: ItemStack): Int =
        ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, lootContext(level, stack), 0)

    private fun lootContext(level: ServerLevel, stack: ItemStack): LootContext =
        LootContext.Builder(
            LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, blockState)
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockPos))
                .withParameter(LootContextParams.CONTAINER, this)
                .withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, stack.takeUnless { it.isEmpty })
                .create(LootContextParamSets.CONTAINER_PROCESS),
        ).create(Optional.empty())

    // `Container.craftingRemainder` accessor shim
    private val ItemStack.craftingRemainder get() = getCraftingRemainder()

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        burnRemaining = input.getIntOr("burn_remaining", 0)
        burnTotal = input.getIntOr("burn_total", 0)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt("burn_remaining", burnRemaining)
        output.putInt("burn_total", burnTotal)
    }

    override fun createMachineMenu(containerId: Int, playerInventory: Inventory): AbstractContainerMenu =
        CombustionGeneratorMenu(
            containerId,
            playerInventory,
            this,
            MachineContainerData(this),
            level?.let { ContainerLevelAccess.create(it, blockPos) } ?: ContainerLevelAccess.NULL,
        )

    companion object {
        const val INPUT_SLOT = 0
        const val OUTPUT_SLOT = 1
        const val SLOTS = 2
    }
}
