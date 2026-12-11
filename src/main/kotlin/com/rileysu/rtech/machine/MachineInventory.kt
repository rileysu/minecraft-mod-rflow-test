package com.rileysu.rtech.machine

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.DelegatingResourceHandler
import net.neoforged.neoforge.transfer.EmptyResourceHandler
import net.neoforged.neoforge.transfer.RangedResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/** How many item slots a machine has: [inputs] first, then [outputs] (ADR 0015). */
data class SlotLayout(val inputs: Int, val outputs: Int) {
    val size: Int get() = inputs + outputs

    /** Slot [n] of the outputs, as an index into the whole inventory. */
    fun output(n: Int = 0): Int = inputs + n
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

    /** What a hopper below the machine sees: the output slots, extract only, and nothing when there are none. */
    val outputView: ResourceHandler<ItemResource> =
        if (layout.outputs == 0) EmptyResourceHandler.instance()
        else ExtractOnly(RangedResourceHandler.of(this, layout.inputs, layout.size))

    override fun isValid(index: Int, resource: ItemResource): Boolean = index < layout.inputs && accepts(index, resource)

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

    /** Takes one item out of [slot]. */
    fun shrink(slot: Int) {
        this[slot] = stack(slot).also { it.shrink(1) }
    }

    private class InsertOnly(delegate: ResourceHandler<ItemResource>) : DelegatingResourceHandler<ItemResource>(delegate) {
        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext) = 0

        override fun extract(resource: ItemResource, amount: Int, transaction: TransactionContext) = 0
    }

    private class ExtractOnly(delegate: ResourceHandler<ItemResource>) : DelegatingResourceHandler<ItemResource>(delegate) {
        override fun isValid(index: Int, resource: ItemResource) = false

        override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext) = 0

        override fun insert(resource: ItemResource, amount: Int, transaction: TransactionContext) = 0
    }
}
