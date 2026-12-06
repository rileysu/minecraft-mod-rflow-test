package com.rileysu.rtech.machine

import net.minecraft.world.Container
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/** A machine output slot: items can be taken out but nothing can be placed in. */
class MachineOutputSlot(container: Container, slot: Int, x: Int, y: Int) : Slot(container, slot, x, y) {
    override fun mayPlace(itemStack: ItemStack): Boolean = false
}
