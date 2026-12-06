package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Tier
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.NonNullList
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.component.DataComponentGetter
import net.minecraft.core.component.DataComponents
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.Mth
import net.minecraft.network.chat.Component
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.ItemContainerContents
import net.minecraft.world.item.crafting.AbstractCookingRecipe
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * Shared RTech machine base (ADR 0014, ADR 0015). One block whose current [tier] lives in the
 * `tier` blockstate; a `facing` blockstate picks the front side; tier-1 machines take item input
 * from the top, give item output from the bottom, expose energy on any face through
 * [Capabilities.Energy.BLOCK], and expose items through [Capabilities.Item.BLOCK]
 * ([ResourceHandler] of [ItemResource]). Server ticks drive [tick] on the server.
 */
abstract class MachineBlockEntity(
    type: BlockEntityType<out MachineBlockEntity>,
    pos: BlockPos,
    state: BlockState,
    /** The shared machine type; its name and tier range key naming and persistence. */
    val machine: Machine,
    slotCount: Int,
    /** The item slot taking input from the top face. */
    val inputSlot: Int,
    /** The item slot giving output from the bottom face. */
    val outputSlot: Int,
) : BlockEntity(type, pos, state), Container, MenuProvider {

    /** Fixed slots; [inputSlot] inserted from top, [outputSlot] extracted from bottom. */
    val items: NonNullList<ItemStack> = NonNullList.withSize(slotCount, ItemStack.EMPTY)

    /** This machine's FE buffer, exposed through [Capabilities.Energy.BLOCK] on every face. */
    abstract val energy: MachineEnergy

    /** Capability-facing item view for [side]; face-restricted to top-in / bottom-out. */
    fun itemHandlerFor(side: Direction?): ResourceHandler<ItemResource> = MachineItemHandler(this, side)

    /** The current tier from the `tier` blockstate; rescales energy when it changes. */
    val tier: Tier
        get() = runCatching { blockState.getValue(MachineBlock.TIER) }.getOrDefault(Tier.ONE)

    /** One server tick; [level] is a [ServerLevel], [pos] this block, [state] current. */
    abstract fun tick(level: ServerLevel, pos: BlockPos, state: BlockState)

    /** This machine's FE buffer at the current tier. */
    protected abstract fun energyCapacity(): Int

    /** Runs one server tick; rescales the buffer to this tier first (ADR 0026). */
    fun serverTick(level: ServerLevel, pos: BlockPos, state: BlockState) {
        energy.updateCapacity(energyCapacity())
        tick(level, pos, state)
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
        if (!result.isEmpty) {
            setChanged()
            if (slot == outputSlot) onOutputTaken()
        }
        return result
    }

    override fun removeItemNoUpdate(slot: Int): ItemStack {
        val stack = items[slot]
        items[slot] = ItemStack.EMPTY
        if (!stack.isEmpty && slot == outputSlot) onOutputTaken()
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

    // ---- shared machine screen (spec #48, server-authoritative menu) ------------

    /** Current operation progress synced to the shared menu; tier-1 progress units. */
    open val progress: Int get() = 0

    /** Total progress for one operation; `0` when no operation can run. */
    open val maxProgress: Int get() = 0

    /** Fuel-burning progress on the lit flame; `0` when not burning. */
    open val litProgress: Int get() = 0

    /** Total lit progress for the current fuel item; `0` when not burning. */
    open val litTotal: Int get() = 0

    /** Whether the machine is currently running (e.g. burning fuel); drives the flame. */
    open val isLit: Boolean get() = false

    /** Public hook firing the output-taken callback (e.g. vanilla XP) once from the menu. */
    fun notifyOutputTaken() = onOutputTaken()

    /** The shared screen title: "<signature material> <machine>" with its tier (ADR 0014). */
    fun menuTitle(): Component =
        Component.translatable("block.${RTech.MOD_ID}.${machine.id}.tier.${tier.key}")

    override fun getDisplayName(): Component = menuTitle()

    /** Opens this machine's shared server-authoritative menu. */
    override fun createMenu(containerId: Int, playerInventory: Inventory, player: Player): AbstractContainerMenu =
        createMachineMenu(containerId, playerInventory)

    /** Concrete machine builds its shared menu; [playerInventory] adds the standard player slots. */
    protected abstract fun createMachineMenu(containerId: Int, playerInventory: Inventory): AbstractContainerMenu

    /** Only [inputSlot] accepts items; output can't be placed. Overrides restrict per machine. */
    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean = slot == inputSlot

    /** Whether a face may put [stack] into [slot]; only [inputSlot]. */
    open fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, direction: Direction?): Boolean =
        slot == inputSlot && canPlaceItem(slot, stack)

    /** Whether a face may pull [stack] out of [slot]; only [outputSlot]. */
    open fun canTakeItemThroughFace(slot: Int, stack: ItemStack, direction: Direction): Boolean = slot == outputSlot

    /** Which slots a face sees; top -> input, bottom -> output, sides -> none (ADR 0015). */
    open fun slotsForFace(direction: Direction): IntArray = when (direction) {
        Direction.UP -> intArrayOf(inputSlot)
        Direction.DOWN -> intArrayOf(outputSlot)
        else -> IntArray(0)
    }

    /** Called when output is removed; electric furnaces pop recipe XP here. */
    protected open fun onOutputTaken() {}

    /** Re-clamps stored FE after a tier change. */
    fun reclampEnergy() {
        energy.updateCapacity(energyCapacity())
    }

    /** Snapshot of current slots for transactional restoration. */
    fun snapshotItems(): NonNullList<ItemStack> = items

    /** Restores slots from a transaction snapshot. */
    fun restoreItems(snapshot: NonNullList<ItemStack>) {
        for (i in items.indices) items[i] = snapshot[i].copy()
    }

    /** Re-applies slot caps and marks changed; called after a committed item change. */
    fun contentsChanged() {
        setChanged()
    }

    /** Sets a slot without caps or change callbacks; used inside transactions. */
    fun setItemSilently(slot: Int, stack: ItemStack) {
        items[slot] = stack
    }

    /** Internal callback for [MachineItemHandler] when output is extracted through the capability. */
    fun outputExtracted(amount: Int) {
        if (amount > 0) onOutputTaken()
    }

    // ---- energy pushing (Generator, ADR 0011, ADR 0028) -------------------------

    /** Every adjacent energy handler (any face, excluding self); a cable face counts as one. */
    fun adjacentEnergyHandlers(level: ServerLevel, pos: BlockPos): List<EnergyHandler> {
        val handlers = mutableListOf<EnergyHandler>()
        for (direction in Direction.entries) {
            val neighbour = pos.relative(direction)
            val handler = level.getCapability(Capabilities.Energy.BLOCK, neighbour, direction.opposite)
            if (handler != null && handler !== energy) handlers.add(handler)
        }
        return handlers
    }

    /**
     * Pushes up to [amount] FE evenly into every adjacent [EnergyHandler], re-splitting leftovers,
     * inside one root transaction (ADR 0028). Returns FE actually moved.
     */
    fun pushEnergy(level: ServerLevel, pos: BlockPos, amount: Int): Int {
        if (amount <= 0) return 0
        val targets = adjacentEnergyHandlers(level, pos)
        if (targets.isEmpty()) return 0
        Transaction.openRoot().use { transaction ->
            val moved = pushEvenly(amount, targets, transaction)
            transaction.commit()
            return moved
        }
    }

    private fun pushEvenly(amount: Int, targets: List<EnergyHandler>, transaction: TransactionContext): Int {
        if (amount <= 0 || targets.isEmpty()) return 0
        // measure acceptable room in a throwaway child transaction, then re-split evenly
        val rooms = targets.map { handler -> probeRoom(handler, amount, transaction) }
        val recipients = mutableListOf<Pair<EnergyHandler, EnergyTarget>>()
        targets.forEachIndexed { index, handler ->
            if (rooms[index] > 0) recipients.add(handler to EnergyTarget(rooms[index], amount))
        }
        if (recipients.isEmpty()) return 0
        val shares = shareEvenly(amount, recipients.map { it.second })
        var moved = 0
        recipients.forEachIndexed { index, (handler, _) ->
            val share = shares[index]
            if (share > 0) moved += handler.insert(share, transaction)
        }
        return moved
    }

    private fun probeRoom(handler: EnergyHandler, amount: Int, parent: TransactionContext): Int {
        // close() aborts the probe, restoring any state it touched
        Transaction.open(parent).use { probe -> return handler.insert(amount, probe) }
    }

    // ---- experience (vanilla furnace parity) ------------------------------------

    /** Vanilla furnace XP: `floor(count * experience)` plus a random fractional chance, orb at block. */
    protected fun createExperience(level: ServerLevel, pos: BlockPos, count: Int, experience: Float) {
        val total = count * experience
        var xp = Mth.floor(total)
        val fraction = Mth.frac(total)
        if (fraction != 0.0f && level.random.nextFloat() < fraction) xp++
        if (xp > 0) ExperienceOrb.award(level, Vec3.atCenterOf(pos), xp)
    }

    /** Experience a used recipe key yields, or 0; [AbstractCookingRecipe] recipes carry it. */
    protected fun recipeXp(level: ServerLevel, key: ResourceKey<Recipe<*>>): Float =
        level.recipeAccess().byKey(key)
            .map { (it.value() as? AbstractCookingRecipe)?.experience() ?: 0.0f }
            .orElse(0.0f)
}
