package com.rileysu.rtech.machine

import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.MachineRecipeInput
import com.rileysu.rtech.recipe.MachineRecipes
import com.rileysu.rtech.recipe.asKotlinRandom
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource

/**
 * Runs `rtech:blooming` recipes on furnace fuel with no energy (Bloomery). It burns 1 tick of fuel per tick, only
 * while a recipe is working, so a coal of 1600 ticks makes 4 operations of 400 ticks. Input slot `n` takes only what
 * input `n` of any blooming recipe takes, so a hopper cannot jam it, and an operation starts only when the output
 * slot has room for the most the recipe can give.
 */
class BloomeryBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(type, pos, state, LAYOUT, ports = { EnergyPorts.None }) {

    /** Ticks of fuel burn the burning fuel has left. */
    var burnRemaining: Int = 0
        private set

    /** The burn time of the fuel that started the burn, which [burnRemaining] counts down from. */
    private var burnTotal: Int = 0

    /** Ticks the working recipe has run. */
    private var done = 0

    /** The flame shows the fuel left. */
    override val progress: Progress get() = Progress(burnRemaining, burnTotal)

    override fun energyHandler(side: Direction?): EnergyHandler? = null

    override fun accepts(slot: Int, resource: ItemResource): Boolean {
        val level = level ?: return false
        val stack = resource.toStack(1)
        return if (slot == FUEL) {
            resource.getComponents().has(DataComponents.COOKING_FUEL)
        } else {
            MachineRecipes.of(level, MachineRecipeKinds.BLOOMING).any { it.accepts(slot, stack) }
        }
    }

    override fun tick(level: ServerLevel) {
        val recipe = workable(level)
        if (recipe == null) {
            done = 0
            return
        }
        if (burnRemaining == 0) startNextFuel(level)
        if (burnRemaining == 0) return
        burnRemaining--
        done++
        if (done >= recipe.ticks) {
            done = 0
            inventory.consume(recipe)
            inventory.produce(recipe, level.random.asKotlinRandom())
        }
        setChanged()
    }

    /** The recipe the inputs match, this tier may run and the output has room for. */
    private fun workable(level: ServerLevel): MachineRecipe? {
        val input = MachineRecipeInput(List(LAYOUT.inputs) { inventory.stack(it) })
        return MachineRecipes.of(level, MachineRecipeKinds.BLOOMING)
            .firstOrNull { it.runsAt(tier) && it.matches(input, level) && inventory.hasRoomFor(it) }
    }

    /** Burns the fuel item in the fuel slot; what it leaves behind, eg a bucket, takes its place. */
    private fun startNextFuel(level: ServerLevel) {
        val fuel = inventory.stack(FUEL)
        if (fuel.isEmpty) return
        val burnTime = burnTime(level, fuel)
        val remainder = fuel.craftingRemainder?.create() ?: ItemStack.EMPTY
        if (burnTime <= 0 || (!remainder.isEmpty && fuel.count > 1)) return
        inventory[FUEL] = if (remainder.isEmpty) fuel.also { it.shrink(1) } else remainder
        burnRemaining = burnTime
        burnTotal = burnTime
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        burnRemaining = input.getIntOr(BURN_KEY, 0)
        burnTotal = input.getIntOr(BURN_TOTAL_KEY, burnRemaining)
        done = input.getIntOr(DONE_KEY, 0)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt(BURN_KEY, burnRemaining)
        output.putInt(BURN_TOTAL_KEY, burnTotal)
        output.putInt(DONE_KEY, done)
    }

    companion object {
        /** The 3 inputs of a blooming recipe, 1 fuel slot and 1 output slot. */
        val LAYOUT = SlotLayout(inputs = 3, outputs = 1, fuel = 1)
        val FUEL = LAYOUT.fuel()
        val OUTPUT = LAYOUT.output()
        private const val BURN_KEY = "burn_remaining"
        private const val BURN_TOTAL_KEY = "burn_total"
        private const val DONE_KEY = "done"
    }
}
