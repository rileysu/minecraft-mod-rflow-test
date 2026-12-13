package com.rileysu.rtech.machine

import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.MachineRecipeInput
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.recipe.MachineRecipes
import com.rileysu.rtech.recipe.asKotlinRandom
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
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

    /** The crushing recipes a level knows; a test swaps it to try recipes the data pack does not have. */
    internal var recipes: (ServerLevel) -> List<MachineRecipe> = { MachineRecipes.of(it, MachineRecipeKinds.CRUSHING) }

    private var done = 0
    private var total = ProcessorStats.PROGRESS_PER_OPERATION

    override val progress: Progress get() = Progress(done, total)

    override fun accepts(slot: Int, resource: ItemResource): Boolean {
        val level = level ?: return false
        val stack = resource.toStack(1)
        return MachineRecipes.of(level, MachineRecipeKinds.CRUSHING).any { it.accepts(slot, stack) }
    }

    override fun inputFilter(level: Level): (ItemStack) -> Boolean =
        MachineRecipes.of(level, MachineRecipeKinds.CRUSHING).let { all -> { stack -> all.any { it.accepts(INPUT, stack) } } }

    override fun tick(level: ServerLevel) {
        val recipe = workable(level)
        if (recipe == null) {
            done = 0
            return
        }
        val stats = ProcessorStats.of(tier)
        if (!energy.spend(stats.fePerTick)) return
        total = recipe.ticks
        done += stats.progressPerTick
        if (done >= recipe.ticks) {
            done = 0
            inventory.consume(recipe)
            inventory.produce(recipe, level.random.asKotlinRandom())
        }
        setChanged()
    }

    /** The recipe the input matches, this tier may run and the outputs have room for. */
    private fun workable(level: ServerLevel): MachineRecipe? {
        val input = MachineRecipeInput(List(LAYOUT.inputs) { inventory.stack(it) })
        return recipes(level).firstOrNull { it.runsAt(tier) && it.matches(input, level) && inventory.hasRoomFor(it) }
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        done = input.getIntOr(PROGRESS_KEY, 0)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt(PROGRESS_KEY, done)
    }

    companion object {
        /** One input, then the main output and the byproduct output. */
        val LAYOUT = SlotLayout(inputs = 1, outputs = 2)
        const val INPUT = 0
        val MAIN = LAYOUT.output(0)
        val BYPRODUCT = LAYOUT.output(1)
        private const val PROGRESS_KEY = "progress"
    }
}
