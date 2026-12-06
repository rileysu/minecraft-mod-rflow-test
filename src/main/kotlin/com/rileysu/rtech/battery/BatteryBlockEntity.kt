package com.rileysu.rtech.battery

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.NonNullList
import net.minecraft.core.component.DataComponentGetter
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.ItemContainerContents
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction

/**
 * A Battery block entity (ADR 0011, Battery; ADR 0023). Stores surplus network energy in a
 * tier-scaled buffer and gives it back on shortfall through [Capabilities.Energy.BLOCK] on every
 * face, capped at its tier's cable limit; it **never pushes**, so a network treats it as storage
 * (ADR 0028). Keeps its energy as the `rtech:energy` item component on break and through the
 * craft-up recipe. A single charge slot ([CHARGE_SLOT]) fills any item exposing
 * [Capabilities.Energy.ITEM] from the buffer each server tick. Items are exposed through
 * [Capabilities.Item.BLOCK]; the shared Battery menu shows the energy bar + charge slot.
 */
class BatteryBlockEntity(
    type: BlockEntityType<out BatteryBlockEntity>,
    pos: BlockPos,
    state: BlockState,
) : BlockEntity(type, pos, state), Container, MenuProvider {

    /** The charge slot index; fills an energy item from the buffer (ADR 0023). */
    val chargeSlot: Int get() = CHARGE_SLOT

    /** Fixed slots: one charge slot. */
    val items: NonNullList<ItemStack> = NonNullList.withSize(SLOTS, ItemStack.EMPTY)

    /** This Battery's FE buffer, exposed through [Capabilities.Energy.BLOCK] on every face. */
    val energy: BatteryEnergy =
        BatteryEnergy(BatteryStats.capacity(tier), BatteryStats.rate(tier)) { setChanged(); invalidateCapabilities() }

    /** The tier from the `tier` blockstate. */
    val tier: Tier
        get() = runCatching { blockState.getValue(BatteryBlock.TIER) }.getOrDefault(Tier.ONE)

    /** This Battery's FE buffer at the current tier. */
    fun energyCapacity(): Int = BatteryStats.capacity(tier)

    /** Capability-facing item view: the single charge slot on every face. */
    val itemHandler: ResourceHandler<ItemResource> get() = BatteryItemHandler(this)

    // ---- ticking: charge the slot from the buffer (ADR 0023) --------------------

    /** One server tick; recharges the charge slot from the buffer, capped at the tier rate. */
    fun serverTick(level: ServerLevel, pos: BlockPos, state: BlockState) {
        energy.updateCapacity(energyCapacity())
        chargeItem(level)
    }

    /**
     * Moves up to the tier rate FE from the buffer into the charge slot's item, if it exposes
     * [Capabilities.Energy.ITEM]. Runs in one transaction; no-op without such an item. Uses
     * [net.neoforged.neoforge.transfer.access.ItemAccess.forHandlerIndex] so the energy lands on
     * the real slot stack (a bare `forStack` would mutate a copy).
     */
    private fun chargeItem(level: ServerLevel) {
        val stack = items[chargeSlot]
        if (stack.isEmpty) return
        val access = net.neoforged.neoforge.transfer.access.ItemAccess.forHandlerIndex(itemHandler, chargeSlot)
        val itemEnergy = access.getCapability(Capabilities.Energy.ITEM) ?: return
        val rate = BatteryStats.rate(tier)
        Transaction.openRoot().use { tx ->
            var moved = 0
            while (moved < rate) {
                val want = minOf(rate - moved, energy.amount)
                if (want <= 0) break
                val given = energy.extract(want, tx)
                if (given <= 0) break
                val accepted = itemEnergy.insert(given, tx)
                if (accepted <= 0) break
                moved += accepted
            }
            if (moved > 0) tx.commit()
        }
    }

    /** Re-clamps stored FE to this tier's buffer after a tier change. */
    fun reclamp() {
        energy.updateCapacity(energyCapacity())
    }

    /** Sets a slot without caps or change callbacks; used inside transactions. */
    fun setItemSilently(slot: Int, stack: ItemStack) {
        items[slot] = stack
    }

    /** Marks the block entity changed after a committed item change. */
    fun contentsChanged() {
        setChanged()
    }

    // ---- persistence ------------------------------------------------------------

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        ContainerHelper.loadAllItems(input, items)
        energy.set(input.getIntOr("energy", 0).coerceIn(0, energy.buffer))
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        ContainerHelper.saveAllItems(output, items)
        output.putInt("energy", energy.amount)
    }

    override fun applyImplicitComponents(components: DataComponentGetter) {
        super.applyImplicitComponents(components)
        components.get(DataComponents.CONTAINER)?.copyInto(items)
        energy.set(components.getOrDefault(RTech.ENERGY, 0).coerceIn(0, energy.buffer))
    }

    override fun collectImplicitComponents(components: DataComponentMap.Builder) {
        super.collectImplicitComponents(components)
        components.set(RTech.TIER, tier)
        components.set(RTech.ENERGY, energy.amount)
        components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items))
    }

    // ---- Container --------------------------------------------------------------

    override fun getContainerSize(): Int = items.size
    override fun isEmpty(): Boolean = items.all { it.isEmpty }
    override fun getItem(slot: Int): ItemStack = items[slot]

    override fun removeItem(slot: Int, amount: Int): ItemStack {
        val result = ContainerHelper.removeItem(items, slot, amount)
        if (!result.isEmpty) setChanged()
        return result
    }

    override fun removeItemNoUpdate(slot: Int): ItemStack {
        val stack = items[slot]
        items[slot] = ItemStack.EMPTY
        if (!stack.isEmpty) setChanged()
        return stack
    }

    override fun setItem(slot: Int, stack: ItemStack) {
        items[slot] = stack
        val max = getMaxStackSize(stack)
        if (stack.count > max) stack.count = max
        setChanged()
    }

    override fun clearContent() {
        items.fill(ItemStack.EMPTY)
        setChanged()
    }

    override fun stillValid(player: Player): Boolean = Container.stillValidBlockEntity(this, player)

    /** Only the charge slot accepts items, and only energy items (ADR 0023). */
    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean =
        slot == chargeSlot && !stack.isEmpty &&
            net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM) != null

    // ---- shared machine screen (spec #48, server-authoritative menu) ------------

    /** The shared screen title: "<signature material> Battery" with its tier. */
    fun menuTitle(): Component =
        Component.translatable("block.${RTech.MOD_ID}.battery.tier.${tier.key}")

    override fun getDisplayName(): Component = menuTitle()

    override fun createMenu(containerId: Int, playerInventory: Inventory, player: Player): AbstractContainerMenu =
        BatteryMenu(
            containerId,
            playerInventory,
            this,
            BatteryContainerData(this),
            level?.let { net.minecraft.world.inventory.ContainerLevelAccess.create(it, blockPos) }
                ?: net.minecraft.world.inventory.ContainerLevelAccess.NULL,
        )

    companion object {
        const val CHARGE_SLOT = 0
        const val SLOTS = 1
    }
}