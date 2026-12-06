package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.SimpleContainerData

/**
 * Combustion Generator menu (spec #48 shared layout): one fuel slot + burn flame + shared energy
 * bar + progress + standard player inventory. Server-authoritative; reuses [MachineMenu].
 */
class CombustionGeneratorMenu(
    containerId: Int,
    inventory: Inventory,
    machineContainer: Container,
    data: ContainerData,
    access: ContainerLevelAccess,
) : MachineMenu(
    RTech.COMBUSTION_GENERATOR_MENU.get(),
    containerId,
    inventory,
    machineContainer,
    data,
    Machine.COMBUSTION_GENERATOR,
    access,
    machineSlotCount = MACHINE_SLOTS,
    menuOutputSlot = -1,
) {
    init {
        // fuel slot; MachineBlockEntity restricts to items with a furnace burn time
        addSlot(MachineSlot(machineContainer, CombustionGeneratorBlockEntity.INPUT_SLOT, FUEL_SLOT_X, FUEL_SLOT_Y))
        addPlayerInventory(INVENTORY_LEFT, INVENTORY_TOP)
    }

    /** Client constructor: synced container + data filled by the server. */
    constructor(containerId: Int, inventory: Inventory) : this(
        containerId,
        inventory,
        SimpleContainer(CombustionGeneratorBlockEntity.SLOTS),
        SimpleContainerData(MachineContainerData.COUNT),
        ContainerLevelAccess.NULL,
    )

    companion object {
        const val MACHINE_SLOTS = 1
        const val FUEL_SLOT_X = 56
        const val FUEL_SLOT_Y = 44
    }
}
