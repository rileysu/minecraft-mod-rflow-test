package com.rileysu.rtech.machine

import com.rileysu.rtech.energy.TickBudgets
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil

/**
 * Stores energy: 100,000 FE at tier 1 and 4× per tier, taken and given at its tier's cable limit on every face
 * (ADR 0011). It never pushes, so an Energy network treats it as storage (ADR 0028), and it fills any item in its
 * charge slot that exposes `Capabilities.Energy.ITEM` (ADR 0023). The base keeps its energy as an item.
 */
class BatteryBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(
        type, pos, state, LAYOUT,
        ports = { tier -> BatteryStats.of(tier).let { EnergyPorts.Storage(it.capacity, it.perTick) } },
        accepts = { _, resource -> resource.toStack().isChargeable() },
    ) {

    private val budgets = TickBudgets<BatteryPort> { level?.gameTime ?: 0 }
    private val faces = (Direction.entries + null).associateWith { side ->
        TickLimitedEnergy(energy, budgets, side) { BatteryStats.of(tier).perTick }
    }

    /** Each face, and no face, moves at most the tier's limit in each direction per tick, however many calls it takes. */
    override fun energyHandler(side: Direction?): EnergyHandler = faces.getValue(side)

    override fun tick(level: ServerLevel) {
        val item = ItemAccess.forHandlerIndex(inventory, CHARGE).getCapability(Capabilities.Energy.ITEM) ?: return
        if (EnergyHandlerUtil.move(energy, item, BatteryStats.of(tier).perTick, null) > 0) setChanged()
    }

    /** Only items that hold energy go in the charge slot by hand. */
    override fun inputFilter(level: Level): (ItemStack) -> Boolean = { it.isChargeable() }

    companion object {
        /** One charge slot and no output. */
        val LAYOUT = SlotLayout(inputs = 1, outputs = 0)
        const val CHARGE = 0

        private fun ItemStack.isChargeable(): Boolean = getCapability(Capabilities.Energy.ITEM, ItemAccess.forStack(this)) != null
    }
}
