package com.rileysu.rtech.machine

import net.minecraft.core.Direction
import net.minecraft.core.NonNullList
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * Face-restricted, transactional [ResourceHandler] over a machine's fixed slots (ADR 0015).
 * `side == null` (direct access) sees every slot; otherwise only [MachineBlockEntity.slotsForFace].
 * Input is inserted only where [MachineBlockEntity.canPlaceItemThroughFace], output extracted only
 * where [MachineBlockEntity.canTakeItemThroughFace]; output extraction fires XP hooks.
 */
class MachineItemHandler(
    private val machine: MachineBlockEntity,
    private val side: Direction? = null,
) : ResourceHandler<ItemResource> {

    /** The slots visible on this face, in order; null side sees all. */
    private fun visibleSlots(): IntArray =
        if (side == null) IntArray(machine.containerSize) { it } else machine.slotsForFace(side)

    /** Converts a face-relative index to a real slot. */
    private fun slotOf(index: Int): Int {
        require(index >= 0) { "negative index $index" }
        val slots = visibleSlots()
        require(index < slots.size) { "index $index out of bounds, size ${slots.size}" }
        return slots[index]
    }

    /** Like [slotOf] but `null` for out-of-range (transfers then no-op instead of throwing). */
    private fun slotOfOrNull(index: Int): Int? {
        if (index < 0) return null
        val slots = visibleSlots()
        return if (index < slots.size) slots[index] else null
    }

    override fun size(): Int = visibleSlots().size

    override fun getResource(index: Int): ItemResource = ItemResource.of(machine.getItem(slotOf(index)))

    override fun getAmountAsLong(index: Int): Long = machine.getItem(slotOf(index)).count.toLong()

    override fun getCapacityAsLong(index: Int, resource: ItemResource): Long {
        val stack = machine.getItem(slotOf(index))
        val max = if (resource.isEmpty) Item.ABSOLUTE_MAX_STACK_SIZE else minOf(resource.maxStackSize, Item.ABSOLUTE_MAX_STACK_SIZE)
        return max.toLong()
    }

    override fun isValid(index: Int, resource: ItemResource): Boolean {
        if (resource.isEmpty) return false
        val slot = slotOf(index)
        return machine.canPlaceItemThroughFace(slot, resource.toStack(1), side)
    }

    private val journal = object : SnapshotJournal<NonNullList<ItemStack>>() {
        override fun createSnapshot(): NonNullList<ItemStack> = copyOf(machine.snapshotItems())
        override fun revertToSnapshot(snapshot: NonNullList<ItemStack>) = machine.restoreItems(snapshot)
        override fun onRootCommit(originalState: NonNullList<ItemStack>) = machine.contentsChanged()
    }

    override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0 || resource.isEmpty) return 0
        val slot = slotOfOrNull(index) ?: return 0
        if (!machine.canPlaceItemThroughFace(slot, resource.toStack(1), side ?: Direction.UP)) return 0

        val existing = machine.getItem(slot)
        // an occupied slot only accepts more of the same item+components
        if (!existing.isEmpty && !ItemStack.isSameItemSameComponents(existing, resource.toStack(1))) return 0
        val stackLimit = machine.getMaxStackSize(resource.toStack(1))
        val toInsert = minOf(amount, stackLimit - existing.count, resource.maxStackSize - existing.count).coerceAtLeast(0)
        if (toInsert <= 0) return 0

        journal.updateSnapshots(transaction)
        if (existing.isEmpty) {
            machine.setItemSilently(slot, resource.toStack(toInsert))
        } else {
            existing.grow(toInsert)
        }
        return toInsert
    }

    override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0 || resource.isEmpty) return 0
        val slot = slotOfOrNull(index) ?: return 0
        val existing = machine.getItem(slot)
        if (existing.isEmpty || !ItemStack.isSameItemSameComponents(existing, resource.toStack(1))) return 0
        if (!machine.canTakeItemThroughFace(slot, existing, side ?: Direction.DOWN)) return 0

        val toExtract = minOf(amount, existing.count)
        if (toExtract <= 0) return 0

        journal.updateSnapshots(transaction)
        existing.shrink(toExtract)
        if (existing.isEmpty) machine.setItemSilently(slot, ItemStack.EMPTY)
        if (slot == machine.outputSlot) machine.outputExtracted(toExtract)
        return toExtract
    }

    private fun copyOf(list: NonNullList<ItemStack>): NonNullList<ItemStack> =
        NonNullList.of(ItemStack.EMPTY, *list.map { it.copy() }.toTypedArray())
}
