package com.rileysu.rtech.machine

import java.util.Optional
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.SimpleContainer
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

/**
 * Burns any item with a furnace burn time and gives energy: at tier 1 it makes 20 FE/t, so a coal of 1600 ticks
 * gives 32,000 FE (ADR 0011). It pauses without burning fuel while its buffer has no room for the next tick,
 * pushes its output evenly into every adjacent energy handler, and never accepts energy.
 */
class CombustionGeneratorBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(
        type, pos, state, LAYOUT,
        ports = { tier -> GeneratorStats.of(tier).let { EnergyPorts.Provider(it.buffer, it.outputPerTick) } },
        accepts = { _, resource -> resource.getComponents().has(DataComponents.COOKING_FUEL) },
    ) {

    /** Ticks of burn time the burning item has left, counted in tier 1 ticks. */
    var burnRemaining: Int = 0
        private set

    /** The burn time of the item that started the burn, which [burnRemaining] counts down from. */
    private var burnTotal: Int = 0

    override val progress: Progress get() = Progress(burnRemaining, burnTotal)

    override fun tick(level: ServerLevel) {
        val stats = GeneratorStats.of(tier)
        val startCost = GeneratorStats.energyOf(stats.burnPerTick)
        if (burnRemaining == 0 && energy.room >= startCost) startNextFuel(level)
        if (burnRemaining > 0) {
            val burned = minOf(stats.burnPerTick, burnRemaining)
            if (energy.room >= GeneratorStats.energyOf(burned)) {
                burnRemaining -= burned
                energy.add(GeneratorStats.energyOf(burned))
                setChanged()
            }
        }
        pushEnergy(level)
    }

    /** Takes one fuel item from the fuel slot, leaving its remainder, eg a bucket, in the output slot. */
    private fun startNextFuel(level: ServerLevel) {
        val fuel = inventory.stack(FUEL)
        if (fuel.isEmpty) return
        val burnTime = burnTime(level, fuel)
        val remainder = fuel.craftingRemainder?.create() ?: ItemStack.EMPTY
        if (burnTime <= 0 || !(remainder.isEmpty || inventory.fits(REMAINDER, remainder))) return
        inventory.shrink(FUEL)
        if (!remainder.isEmpty) inventory.add(REMAINDER, remainder)
        burnRemaining = burnTime
        burnTotal = burnTime
    }

    private fun burnTime(level: ServerLevel, fuel: ItemStack): Int {
        val context = LootContext.Builder(
            LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, blockState)
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockPos))
                .withParameter(LootContextParams.CONTAINER, SimpleContainer(fuel))
                .withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, fuel)
                .create(LootContextParamSets.CONTAINER_PROCESS),
        ).create(Optional.empty())
        return ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        burnRemaining = input.getIntOr(BURN_KEY, 0)
        burnTotal = input.getIntOr(BURN_TOTAL_KEY, burnRemaining)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt(BURN_KEY, burnRemaining)
        output.putInt(BURN_TOTAL_KEY, burnTotal)
    }

    companion object {
        /** One fuel slot in, one slot out for what fuel leaves behind. */
        val LAYOUT = SlotLayout(inputs = 1, outputs = 1)
        const val FUEL = 0
        val REMAINDER = LAYOUT.output()
        private const val BURN_KEY = "burn_remaining"
        private const val BURN_TOTAL_KEY = "burn_total"
    }
}
