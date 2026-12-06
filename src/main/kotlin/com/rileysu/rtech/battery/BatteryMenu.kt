package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.machine.MachineSlot
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.SimpleContainerData

/**
 * Battery menu (spec #48 shared layout + ADR 0023 charge slot): one charge slot + shared energy
 * bar + standard player inventory. Server-authoritative. Reuses the shared
 * [com.rileysu.rtech.machine.MachineMenu] base, so shift-click and the player inventory behave as
 * on every machine; the charge slot only accepts energy items ([BatteryBlockEntity.canPlaceItem]).
 */
class BatteryMenu(
    containerId: Int,
    inventory: Inventory,
    machineContainer: Container,
    data: ContainerData,
    access: ContainerLevelAccess,
) : com.rileysu.rtech.machine.MachineMenu(
    RTech.BATTERY_MENU.get(),
    containerId,
    inventory,
    machineContainer,
    data,
    com.rileysu.rtech.machine.Machine.BATTERY,
    access,
    machineSlotCount = MACHINE_SLOTS,
    menuOutputSlot = -1,
) {
    init {
        addSlot(MachineSlot(machineContainer, BatteryBlockEntity.CHARGE_SLOT, CHARGE_SLOT_X, CHARGE_SLOT_Y))
        addPlayerInventory(INVENTORY_LEFT, INVENTORY_TOP)
    }

    /** Client constructor: synced container + data filled by the server. */
    constructor(containerId: Int, inventory: Inventory) : this(
        containerId,
        inventory,
        SimpleContainer(BatteryBlockEntity.SLOTS),
        SimpleContainerData(BatteryContainerData.COUNT),
        ContainerLevelAccess.NULL,
    )

    companion object {
        const val MACHINE_SLOTS = 1
        const val CHARGE_SLOT_X = 56
        const val CHARGE_SLOT_Y = 44
    }
}