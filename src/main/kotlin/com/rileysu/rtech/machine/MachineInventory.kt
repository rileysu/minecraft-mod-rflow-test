package com.rileysu.rtech.machine

import com.rileysu.rtech.recipe.MachineRecipe
import com.rileysu.rtech.recipe.rollAmount
import kotlin.random.Random
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.DelegatingResourceHandler
import net.neoforged.neoforge.transfer.EmptyResourceHandler
import net.neoforged.neoforge.transfer.RangedResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * How many item slots a machine has: [inputs] first, then [fuel] slots a machine burns for its work, then [outputs]
 * (ADR 0015). The inputs go in the top, the fuel in the sides and the outputs come out the bottom.
 */
data class SlotLayout(val inputs: Int, val outputs: Int, val fuel: Int = 0) {
    val size: Int get() = inputs + fuel + outputs

    /** Slot [n] of the fuel, as an index into the whole inventory. */
    fun fuel(n: Int = 0): Int = inputs + n

    /** Slot [n] of the outputs, as an index into the whole inventory. */
    fun output(n: Int = 0): Int = inputs + fuel + n
}

/**
 * A machine's item slots. The machine reads and writes them directly, while the outside sees [inputView],
 * which only accepts items the machine can use, and [outputView], which only gives items out.
 */
class MachineInventory(
    private val layout: SlotLayout,
    private val accepts: (slot: Int, ItemResource) -> Boolean,
    private val changed: () -> Unit,
) : ItemStacksResourceHandler(layout.size) {

    /** What a hopper above the machine sees: the input slots, insert only. */
    val inputView: ResourceHandler<ItemResource> = InsertOnly(RangedResourceHandler.of(this, 0, layout.inputs))

    /** What a hopper beside the machine sees: the fuel slots, insert only, and nothing when there are none. */
    val fuelView: ResourceHandler<ItemResource>? =
        if (layout.fuel == 0) null else InsertOnly(RangedResourceHandler.of(this, layout.inputs, layout.output()))

    /**
     * What a hopper below the machine sees: the output slots and the fuel slots, extract only. A fuel slot gives only
     * what is not fuel, eg the empty bucket a lava bucket leaves, like the bottom of a vanilla furnace.
     */
    val outputView: ResourceHandler<ItemResource> =
        if (layout.outputs == 0 && layout.fuel == 0) EmptyResourceHandler.instance()
        else ExtractOnly(RangedResourceHandler.of(this, layout.inputs, layout.size), layout.fuel) { slot, resource -> accepts(layout.inputs + slot, resource) }

    override fun isValid(index: Int, resource: ItemResource): Boolean = index < layout.output() && accepts(index, resource)

    override fun onContentsChanged(index: Int, previousContents: ItemStack) = changed()

    /** A copy of the stack in [slot]. */
    fun stack(slot: Int): ItemStack = getResource(slot).toStack(getAmountAsInt(slot))

    /** Puts [stack] in [slot], whatever the slot held. */
    operator fun set(slot: Int, stack: ItemStack) = set(slot, ItemResource.of(stack), stack.count)

    /** Whether [stack] fits in [slot] on top of what it holds, ignoring [isValid]. */
    fun fits(slot: Int, stack: ItemStack): Boolean {
        val held = stack(slot)
        return held.isEmpty || (ItemStack.isSameItemSameComponents(held, stack) && held.count + stack.count <= held.maxStackSize)
    }

    /** Adds [stack] to [slot]; [fits] must hold. */
    fun add(slot: Int, stack: ItemStack) {
        val held = stack(slot)
        this[slot] = if (held.isEmpty) stack.copy() else held.also { it.grow(stack.count) }
    }

    /** Takes [count] items out of [slot]. */
    fun shrink(slot: Int, count: Int = 1) {
        this[slot] = stack(slot).also { it.shrink(count) }
    }

    /** Whether each output slot of [recipe] has room for the most its output can give, so nothing is voided. */
    fun hasRoomFor(recipe: MachineRecipe): Boolean =
        recipe.outputs.withIndex().all { (n, output) -> fits(layout.output(n), ItemStack(output.item, output.ceiling)) }

    /** Takes each input of [recipe] out of its input slot. */
    fun consume(recipe: MachineRecipe) = recipe.inputs.forEachIndexed { slot, input -> shrink(slot, input.count()) }

    /** Rolls each output of [recipe] and adds it to its output slot; [hasRoomFor] must hold. */
    fun produce(recipe: MachineRecipe, random: Random) = recipe.outputs.forEachIndexed { n, output ->
        val count = rollAmount(output.amount, random)
        if (count > 0) add(layout.output(n), ItemStack(output.item, count))
    }

    private class InsertOnly(delegate: ResourceHandler<ItemResource>) : DelegatingResourceHandler<ItemResource>(delegate) {
        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext) = 0

        override fun extract(resource: ItemResource, amount: Int, transaction: TransactionContext) = 0
    }

    /**
     * Gives out what is in its slots, takes nothing in, and keeps what [keeps] says it does in the first [kept]
     * slots, eg fuel a machine still needs to burn.
     */
    private class ExtractOnly(
        private val range: ResourceHandler<ItemResource>,
        private val kept: Int,
        private val keeps: (slot: Int, ItemResource) -> Boolean,
    ) : DelegatingResourceHandler<ItemResource>(range) {
        override fun isValid(index: Int, resource: ItemResource) = false

        override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext) = 0

        override fun insert(resource: ItemResource, amount: Int, transaction: TransactionContext) = 0

        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int =
            if (index < kept && keeps(index, resource)) 0 else range.extract(index, resource, amount, transaction)

        override fun extract(resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
            var taken = 0
            for (index in 0 until size()) {
                if (taken >= amount) break
                taken += extract(index, resource, amount - taken, transaction)
            }
            return taken
        }
    }
}
