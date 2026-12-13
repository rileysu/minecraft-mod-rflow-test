package com.rileysu.rtech.machine

import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.RecipeRunner
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.transfer.item.ItemResource

/**
 * Runs `rtech:crushing` recipes on energy (Crusher). It draws its tier's FE/t (ADR 0026) while a recipe works, runs a
 * recipe only at the recipe's minimum tier or above (ADR 0016), and starts an operation only when each output slot
 * has room for the most its output can give. The input slot takes only what a crushing recipe takes, so a hopper
 * cannot jam it. Output 0 is the main dust and output 1 the byproduct.
 */
class CrusherBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(type, pos, state, LAYOUT, ports = { tier -> EnergyPorts.Consumer(ProcessorStats.of(tier).buffer) }) {

    private val runner = RecipeRunner(MachineRecipeKinds.CRUSHING, LAYOUT)

    /** The crushing recipes a level knows; a test swaps it to try recipes the data pack does not have. */
    internal var recipes: (Level) -> List<MachineRecipe>
        get() = runner.recipes
        set(value) { runner.recipes = value }

    override val progress: Progress
        get() = Progress(runner.done, runner.total.takeIf { it > 0 } ?: ProcessorStats.PROGRESS_PER_OPERATION)

    override fun accepts(slot: Int, resource: ItemResource): Boolean {
        val level = level ?: return false
        return runner.accepts(level, slot, resource.toStack(1))
    }

    override fun tick(level: ServerLevel) {
        val stats = ProcessorStats.of(tier)
        val changed = runner.tick(level, tier, inventory) { if (energy.spend(stats.fePerTick)) stats.progressPerTick else 0 }
        if (changed) setChanged()
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        runner.load(input)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        runner.save(output)
    }

    companion object {
        /** One input, then the main output and the byproduct output. */
        val LAYOUT = MachineRecipeKinds.CRUSHING.let { SlotLayout(inputs = it.inputSlots, outputs = it.outputSlots) }
        const val INPUT = 0
        val MAIN = LAYOUT.output(0)
        val BYPRODUCT = LAYOUT.output(1)
    }
}
