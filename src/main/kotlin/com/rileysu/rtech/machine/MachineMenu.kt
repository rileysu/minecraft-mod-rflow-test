package com.rileysu.rtech.machine

import com.rileysu.rtech.material.Tier
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * Shared server-authoritative machine menu (spec #48). One layout reused by every machine:
 * machine slots (added by subclasses) then the standard player inventory; shared synced
 * [MachineContainerData]; shift-click moves items to the right machine slot and output back to the
 * player inventory. Works on a dedicated server. Later machines reuse this base.
 *
 * Synced data reads (see [MachineContainerData]): [energy], [energyCapacity], [progress],
 * [maxProgress], [litProgress], [litTotal], [isLit], [tier].
 */
abstract class MachineMenu(
    menuType: MenuType<out MachineMenu>,
    containerId: Int,
    /** The player inventory; standard slots are added below the machine slots. */
    protected val playerInventory: Inventory,
    /** The machine container; on a client a synced [net.minecraft.world.SimpleContainer]. */
    protected val machineContainer: Container,
    /** Shared synced data; on a server [MachineContainerData], on a client synced copy. */
    protected val data: ContainerData,
    /** The shared machine type. */
    val machine: Machine,
    /** Server-authoritative block access for [stillValid]; [ContainerLevelAccess.NULL] on client. */
    protected val access: ContainerLevelAccess,
    /** Number of machine slots added before the player inventory. */
    val machineSlotCount: Int,
    /** Menu index of the machine output slot, or `-1` if this machine has no output slot. */
    val menuOutputSlot: Int,
) : AbstractContainerMenu(menuType, containerId) {

    /** Current stored FE. */
    val energy: Int get() = data.get(MachineContainerData.ENERGY)

    /** FE buffer at this tier. */
    val energyCapacity: Int get() = data.get(MachineContainerData.ENERGY_CAPACITY)

    /** Current operation progress. */
    val progress: Int get() = data.get(MachineContainerData.PROGRESS)

    /** Total progress for one operation. */
    val maxProgress: Int get() = data.get(MachineContainerData.MAX_PROGRESS)

    /** Current fuel-burning progress. */
    val litProgress: Int get() = data.get(MachineContainerData.LIT_PROGRESS)

    /** Total lit progress for the current fuel. */
    val litTotal: Int get() = data.get(MachineContainerData.LIT_TOTAL)

    /** Whether the machine is running/lit. */
    val isLit: Boolean get() = data.get(MachineContainerData.LIT) != 0

    /** Machine tier (1-based). */
    val tier: Tier get() = Tier.entries.getOrElse(data.get(MachineContainerData.TIER) - 1) { Tier.ONE }

    /** 0..1 operation progress; `0` when no operation can run. */
    val progressFraction: Float get() = if (maxProgress <= 0) 0f else (progress.toFloat() / maxProgress).coerceIn(0f, 1f)

    /** 0..1 fuel-burning progress for the flame; `0` when not burning. */
    val litFraction: Float get() = if (litTotal <= 0) 0f else (litProgress.toFloat() / litTotal).coerceIn(0f, 1f)

    /** 0..1 energy fraction; `0` when no buffer. */
    val energyFraction: Float get() = if (energyCapacity <= 0) 0f else (energy.toFloat() / energyCapacity).coerceIn(0f, 1f)

    /** Adds the standard player inventory below machine slots; call after adding machine slots. */
    protected fun addPlayerInventory(left: Int, top: Int) {
        addStandardInventorySlots(playerInventory, left, top)
    }

    override fun stillValid(player: Player): Boolean = machineContainer.stillValid(player)

    /** Shared shift-click: machine slots out to player inventory; player items into machine slots. */
    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack {
        val slot = slots.getOrNull(slotIndex) ?: return ItemStack.EMPTY
        if (!slot.hasItem()) return ItemStack.EMPTY

        val stack = slot.item
        val original = stack.copy()
        val total = slots.size

        if (slotIndex < machineSlotCount) {
            // out of a machine slot -> player inventory (backwards, like vanilla output)
            if (!moveItemStackTo(stack, machineSlotCount, total, true)) return ItemStack.EMPTY
            if (slotIndex == menuOutputSlot) {
                slot.onQuickCraft(stack, original)
                // moveItemStackTo mutates the stack directly; notify output-taken once (e.g. XP)
                (machineContainer as? MachineBlockEntity)?.notifyOutputTaken()
            }
        } else if (!moveToMachineSlots(stack) && !moveWithinPlayerInventory(stack, slotIndex, machineSlotCount, total)) {
            return ItemStack.EMPTY
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        if (stack.count == original.count) return ItemStack.EMPTY
        slot.onTake(player, stack)
        return original
    }

    /** Moves [stack] into the first machine slot that accepts it; never the output slot. */
    private fun moveToMachineSlots(stack: ItemStack): Boolean {
        for (i in 0 until machineSlotCount) {
            if (i == menuOutputSlot) continue
            val target = slots[i]
            if (target.mayPlace(stack) && moveItemStackTo(stack, i, i + 1, false)) return true
            if (stack.isEmpty()) return true
        }
        return false
    }

    /** Vanilla inventory <-> hotbar shuffle for slots within the player inventory. */
    private fun moveWithinPlayerInventory(stack: ItemStack, slotIndex: Int, inventoryStart: Int, total: Int): Boolean {
        val inventoryEnd = total - HOTBAR_SIZE
        return if (slotIndex in inventoryStart until inventoryEnd) {
            moveItemStackTo(stack, inventoryEnd, total, false)
        } else {
            moveItemStackTo(stack, inventoryStart, inventoryEnd, false)
        }
    }

    companion object {
        /** Player hotbar size; player inventory slots split main + hotbar. */
        const val HOTBAR_SIZE = 9

        /** Shared standard player-inventory origin under machine slots. */
        const val INVENTORY_LEFT = 8
        const val INVENTORY_TOP = 84
    }
}
