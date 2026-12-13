package com.rileysu.rtech.recipe

import com.rileysu.rtech.machine.MachineInventory
import com.rileysu.rtech.machine.SlotLayout
import com.rileysu.rtech.material.Tier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput

/**
 * The run loop every recipe machine shares: pick the recipe the inputs match, this tier may run and the outputs have
 * room for, count progress while the machine has power, and on finishing consume the inputs and produce the outputs.
 * A machine says only where its power comes from, as the `advance` of [tick] (burn a fuel tick, spend FE).
 * Progress resets when no recipe is workable.
 */
class RecipeRunner(private val kind: MachineRecipeKind, private val layout: SlotLayout) {

    /** The recipes of [kind] a level knows; a test swaps it to try recipes the data pack does not have. */
    internal var recipes: (Level) -> List<MachineRecipe> = { MachineRecipes.of(it, kind) }

    /** Progress made on the working recipe, in the machine's own units. */
    var done: Int = 0
        private set

    /** What [done] counts to for the working recipe, `0` before any has run. */
    var total: Int = 0
        private set

    /** Whether input slot [slot] takes [stack] for some recipe of the kind; the slot filter. */
    fun accepts(level: Level, slot: Int, stack: ItemStack): Boolean = recipes(level).any { it.accepts(slot, stack) }

    /**
     * Runs one tick of the machine at [tier]. [advance] is asked once a recipe is workable and returns the progress
     * the machine's power buys this tick, `0` when it has none. Returns whether anything changed.
     */
    fun tick(level: ServerLevel, tier: Tier, inventory: MachineInventory, advance: (MachineRecipe) -> Int): Boolean {
        val recipe = workable(level, tier, inventory)
        if (recipe == null) {
            done = 0
            return false
        }
        val step = advance(recipe)
        if (step <= 0) return false
        total = recipe.ticks
        done += step
        if (done >= recipe.ticks) {
            done = 0
            inventory.consume(recipe)
            inventory.produce(recipe, level.random.asKotlinRandom())
        }
        return true
    }

    private fun workable(level: ServerLevel, tier: Tier, inventory: MachineInventory): MachineRecipe? {
        val input = MachineRecipeInput(List(layout.inputs) { inventory.stack(it) })
        return recipes(level).firstOrNull { it.runsAt(tier) && it.matches(input, level) && inventory.hasRoomFor(it) }
    }

    fun load(input: ValueInput) {
        done = input.getIntOr(DONE_KEY, 0)
    }

    fun save(output: ValueOutput) {
        output.putInt(DONE_KEY, done)
    }

    private companion object {
        const val DONE_KEY = "recipe_progress"
    }
}
