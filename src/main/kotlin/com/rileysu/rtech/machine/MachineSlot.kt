package com.rileysu.rtech.machine

import net.minecraft.world.Container
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/**
 * A machine input slot: [mayPlace] asks the container's [Container.canPlaceItem] (machines restrict
 * what may enter, e.g. fuel or smeltable items); nothing else changes.
 */
class MachineSlot(container: Container, slot: Int, x: Int, y: Int) : Slot(container, slot, x, y) {
    override fun mayPlace(itemStack: ItemStack): Boolean = container.canPlaceItem(getContainerSlot(), itemStack)
}
