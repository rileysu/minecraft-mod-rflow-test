package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.SimpleContainerData

/**
 * Electric Furnace menu (spec #48 shared layout): input + output slots + shared energy bar +
 * progress arrow + standard player inventory. Server-authoritative; reuses [MachineMenu].
 */
class ElectricFurnaceMenu(
    containerId: Int,
    inventory: Inventory,
    machineContainer: Container,
    data: ContainerData,
    access: ContainerLevelAccess,
) : MachineMenu(
    RTech.ELECTRIC_FURNACE_MENU.get(),
    containerId,
    inventory,
    machineContainer,
    data,
    Machine.ELECTRIC_FURNACE,
    access,
    machineSlotCount = MACHINE_SLOTS,
    menuOutputSlot = OUTPUT_SLOT_IN_MENU,
) {
    init {
        addSlot(MachineSlot(machineContainer, ElectricFurnaceBlockEntity.INPUT_SLOT, INPUT_SLOT_X, INPUT_SLOT_Y))
        addSlot(MachineOutputSlot(machineContainer, ElectricFurnaceBlockEntity.OUTPUT_SLOT, OUTPUT_SLOT_X, OUTPUT_SLOT_Y))
        addPlayerInventory(INVENTORY_LEFT, INVENTORY_TOP)
    }

    /** Client constructor: synced container + data filled by the server. */
    constructor(containerId: Int, inventory: Inventory) : this(
        containerId,
        inventory,
        SimpleContainer(ElectricFurnaceBlockEntity.SLOTS),
        SimpleContainerData(MachineContainerData.COUNT),
        ContainerLevelAccess.NULL,
    )

    companion object {
        const val MACHINE_SLOTS = 2
        const val OUTPUT_SLOT_IN_MENU = 1
        const val INPUT_SLOT_X = 56
        const val INPUT_SLOT_Y = 26
        const val OUTPUT_SLOT_X = 116
        const val OUTPUT_SLOT_Y = 35
    }
}
