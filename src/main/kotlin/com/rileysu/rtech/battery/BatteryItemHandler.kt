package com.rileysu.rtech.battery

import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * A transactional [ResourceHandler] over a Battery's single charge slot (ADR 0023). Inserts only
 * an item exposing [net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM] (so the slot
 * charges energy items, never plain ones); extraction always allowed. Backs [BatteryBlockEntity]
 * through [net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK].
 */
class BatteryItemHandler(
    private val battery: BatteryBlockEntity,
) : ResourceHandler<ItemResource> {

    override fun size(): Int = 1

    override fun getResource(index: Int): ItemResource = ItemResource.of(battery.getItem(index))

    override fun getAmountAsLong(index: Int): Long = battery.getItem(index).count.toLong()

    override fun getCapacityAsLong(index: Int, resource: ItemResource): Long {
        val stack = battery.getItem(index)
        val max = if (resource.isEmpty) 1 else minOf(resource.maxStackSize, stack.maxStackSize)
        return max.toLong()
    }

    override fun isValid(index: Int, resource: ItemResource): Boolean {
        if (resource.isEmpty) return false
        return net.neoforged.neoforge.transfer.access.ItemAccess.forStack(resource.toStack(1))
            .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null
    }

    private val journal = object : SnapshotJournal<ItemStack>() {
        override fun createSnapshot(): ItemStack = battery.getItem(0).copy()
        override fun revertToSnapshot(snapshot: ItemStack) { battery.setItemSilently(0, snapshot) }
        override fun onRootCommit(originalState: ItemStack) { battery.contentsChanged() }
    }

    override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0 || resource.isEmpty) return 0
        if (!isValid(index, resource)) return 0

        val existing = battery.getItem(0)
        if (!existing.isEmpty && !ItemStack.isSameItemSameComponents(existing, resource.toStack(1))) return 0
        val stackLimit = battery.getMaxStackSize(resource.toStack(1))
        val toInsert = minOf(amount, stackLimit - existing.count, resource.maxStackSize - existing.count).coerceAtLeast(0)
        if (toInsert <= 0) return 0

        journal.updateSnapshots(transaction)
        if (existing.isEmpty) {
            battery.setItemSilently(0, resource.toStack(toInsert))
        } else {
            existing.grow(toInsert)
        }
        return toInsert
    }

    override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        if (amount == 0 || resource.isEmpty) return 0
        val existing = battery.getItem(0)
        if (existing.isEmpty || !ItemStack.isSameItemSameComponents(existing, resource.toStack(1))) return 0

        val toExtract = minOf(amount, existing.count)
        if (toExtract <= 0) return 0

        journal.updateSnapshots(transaction)
        existing.shrink(toExtract)
        if (existing.isEmpty) battery.setItemSilently(0, ItemStack.EMPTY)
        return toExtract
    }
}