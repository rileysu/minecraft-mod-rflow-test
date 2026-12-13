package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechMenus
import com.rileysu.rtech.material.Tier
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.SimpleContainerData
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.transfer.IndexModifier
import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot

/**
 * The one menu every machine opens (ADR 0015): the machine's slots from [MachineGui] and the player inventory.
 * The server's menu reads the real [MachineBlockEntity], and the client's mirrors its slots and [status], which
 * the server syncs as [MachineStatus] words. [host] on the client is only asked what the machine is.
 */
class MachineMenu private constructor(
    containerId: Int,
    playerInventory: Inventory,
    private val host: MachineBlockEntity,
    private val inventory: MachineInventory,
    private val data: ContainerData,
) : AbstractContainerMenu(RTechMenus.MACHINE.get(), containerId) {

    private val layout: SlotLayout = host.layout

    /** The machine this menu is for, and the tier it is at. */
    val machine: Machine = (host.blockState.block as MachineBlock).machine
    val tier: Tier = host.tier

    /** What the screen shows now, as far as the last sync. */
    val status: MachineStatus get() = MachineStatus.of(data::get)

    init {
        val acceptsInput = host.inputFilter(playerInventory.player.level())
        MachineGui.slots(layout).forEachIndexed { index, spot ->
            addSlot(
                if (index < layout.output()) InputSlot(inventory, index, spot, acceptsInput)
                else OutputSlot(inventory, index, spot, playerInventory.player, host),
            )
        }
        addStandardInventorySlots(playerInventory, MachineGui.INVENTORY_X, MachineGui.INVENTORY_Y)
        addDataSlots(data)
    }

    override fun stillValid(player: Player): Boolean =
        host.level?.isClientSide == true || Container.stillValidBlockEntity(host, player)

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack {
        val slot = slots[slotIndex]
        if (!slot.hasItem()) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val machineEnd = layout.size
        val mainEnd = machineEnd + MAIN_SLOTS
        val playerEnd = mainEnd + HOTBAR_SLOTS
        val moved = when {
            slotIndex < layout.output() -> moveItemStackTo(stack, machineEnd, playerEnd, false)
            slotIndex < machineEnd -> moveItemStackTo(stack, machineEnd, playerEnd, true)
            else -> moveItemStackTo(stack, 0, layout.output(), false) ||
                if (slotIndex < mainEnd) moveItemStackTo(stack, mainEnd, playerEnd, false)
                else moveItemStackTo(stack, machineEnd, mainEnd, false)
        }
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        if (stack.count == original.count) return ItemStack.EMPTY
        slot.onTake(player, stack)
        return original
    }

    /** An input slot, which takes what the machine's inventory and its recipes accept. */
    private class InputSlot(
        inventory: MachineInventory,
        index: Int,
        spot: SlotSpot,
        private val acceptsInput: (ItemStack) -> Boolean,
    ) : ResourceHandlerSlot(inventory, IndexModifier(inventory::set), index, spot.x, spot.y) {
        override fun mayPlace(stack: ItemStack): Boolean = super.mayPlace(stack) && acceptsInput(stack)
    }

    /** An output slot, which takes nothing in and tells the machine when a player takes from it. */
    private class OutputSlot(
        inventory: MachineInventory,
        index: Int,
        spot: SlotSpot,
        private val owner: Player,
        private val host: MachineBlockEntity,
    ) : ResourceHandlerSlot(inventory, IndexModifier(inventory::set), index, spot.x, spot.y) {
        override fun onTake(player: Player, stack: ItemStack) {
            if (owner is ServerPlayer) host.onOutputTaken(owner)
            super.onTake(player, stack)
        }
    }

    companion object {
        private const val MAIN_SLOTS = 27
        private const val HOTBAR_SLOTS = 9

        /** The menu a player opens on the server, reading [machine] directly. */
        fun onServer(containerId: Int, inventory: Inventory, machine: MachineBlockEntity): MachineMenu =
            MachineMenu(containerId, inventory, machine, machine.inventory, ServerStatus(machine))

        /** The menu the client builds when the server opens one, from the machine's position in [buffer]. */
        fun onClient(containerId: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf): MachineMenu {
            val host = inventory.player.level().getBlockEntity(buffer.readBlockPos())
            require(host is MachineBlockEntity) { "the opened block is not an RTech machine" }
            return MachineMenu(containerId, inventory, host, host.detachedInventory(), SimpleContainerData(MachineStatus.WORDS))
        }
    }

    /** The words of [machine]'s status, read as the server syncs them. */
    private class ServerStatus(private val machine: MachineBlockEntity) : ContainerData {
        override fun get(dataId: Int): Int = machine.status.word(dataId)

        override fun set(dataId: Int, value: Int) = Unit

        override fun getCount(): Int = MachineStatus.WORDS
    }
}
