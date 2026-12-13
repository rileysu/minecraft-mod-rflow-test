package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.material.Tier
import java.util.Optional
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.component.CookingFuel
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponentGetter
import net.minecraft.core.component.DataComponentMap
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.Containers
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
 * The base every RTech machine builds on: a [tier] read from the block's `tier` blockstate, an [energy] buffer
 * sized by it, an [inventory] and the capabilities that expose them. A machine only says how big its buffer is
 * at each tier ([ports]), which slots it has ([layout]) and what it does each tick ([tick]).
 *
 * The base keeps tier and energy in data components when the block drops and restores them when it is placed
 * (ADR 0014), drops the inventory like a furnace, and saves energy and inventory with the block.
 * Item faces are fixed like a vanilla furnace's, input on top and output on the bottom (ADR 0015).
 */
abstract class MachineBlockEntity(
    type: BlockEntityType<*>,
    pos: BlockPos,
    state: BlockState,
    val layout: SlotLayout,
    private val ports: (Tier) -> EnergyPorts,
) : BlockEntity(type, pos, state), MenuProvider {

    /** The tier the block's `tier` blockstate holds. */
    val tier: Tier get() = Tier.of(blockState.getValue(MachineBlock.TIER))

    val energy: MachineEnergy = MachineEnergy(ports(Tier.of(state.getValue(MachineBlock.TIER)))) { setChanged() }

    val inventory: MachineInventory = MachineInventory(layout, ::accepts) { setChanged() }

    /** Runs once per server tick. */
    abstract fun tick(level: ServerLevel)

    /** How far the machine is through its work; a machine that works says so by overriding this. */
    open val progress: Progress get() = Progress.NONE

    /** What the machine's screen shows now. */
    val status: MachineStatus get() = MachineStatus(energy.stored, energy.capacityAsInt, progress)

    /**
     * Whether input or fuel [slot] takes [resource], for hoppers and for hands alike; a machine narrows this to what it
     * uses. [level] is the server's or the client's, so a machine with recipes reads them where they are synced.
     */
    open fun accepts(slot: Int, resource: ItemResource): Boolean = true

    /** Whether a stack may be put in an input slot by hand in [level]; a machine with recipes narrows this to them. */
    open fun inputFilter(level: Level): (ItemStack) -> Boolean = { true }

    /** Runs when [player] takes the machine's output through its screen. */
    open fun onOutputTaken(player: ServerPlayer) {}

    /** An empty inventory shaped like this machine's, for the client side of its screen to mirror the server's slots. */
    fun detachedInventory(): MachineInventory = MachineInventory(layout, ::accepts) {}

    /** The machine's name with its tier, eg `Bronze Combustion Generator`. */
    override fun getDisplayName(): Component = Component.translatable((blockState.block as MachineBlock).nameKey(tier))

    override fun createMenu(containerId: Int, inventory: Inventory, player: Player): AbstractContainerMenu =
        MachineMenu.onServer(containerId, inventory, this)

    /** The `EnergyHandler` on [side]: the same buffer on every face, `null` meaning no face. */
    @Suppress("UNUSED_PARAMETER")
    open fun energyHandler(side: Direction?): EnergyHandler? = energy

    /**
     * The item handler on [side]: the input slots on top, the output slots (and any empty fuel container) on the bottom, and the fuel slots on the
     * sides for a machine that burns fuel, none for a machine that does not.
     */
    fun itemHandler(side: Direction?): ResourceHandler<ItemResource>? = when (side) {
        Direction.UP -> inventory.inputView
        Direction.DOWN -> inventory.outputView
        null -> inventory
        else -> inventory.fuelView
    }

    /** How many ticks [fuel] burns for in this machine, read like a furnace does, `0` for what is not fuel. */
    protected fun burnTime(level: ServerLevel, fuel: ItemStack): Int {
        val context = LootContext.Builder(
            LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, blockState)
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockPos))
                .withParameter(LootContextParams.CONTAINER, SimpleContainer(fuel))
                .withOptionalParameter(NeoForgeLootContextParams.QUERIED_STACK, fuel)
                .create(LootContextParamSets.CONTAINER_PROCESS),
        ).create(Optional.empty())
        return ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0)
    }

    /**
     * Pushes up to the machine's output into the energy handlers on the adjacent faces, evenly (ADR 0028).
     * Each handler is asked what it accepts in a transaction that is not committed, the energy is shared with
     * [EvenSplit], and the shares are inserted and taken from the buffer in one committed transaction.
     */
    protected fun pushEnergy(level: ServerLevel) {
        val targets = Direction.entries.mapNotNull { side ->
            level.getCapability(Capabilities.Energy.BLOCK, blockPos.relative(side), side.opposite)
        }
        Transaction.openRoot().use { transaction ->
            val available = Transaction.open(transaction).use { probe -> energy.extract(energy.stored, probe) }
            val accepted = targets.map { target ->
                Transaction.open(transaction).use { probe -> target.insert(available, probe) }
            }
            val sent = targets.zip(EvenSplit.share(available, accepted)).sumOf { (target, share) ->
                if (share > 0) target.insert(share, transaction) else 0
            }
            energy.extract(sent, transaction)
            transaction.commit()
        }
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        energy.set(input.getIntOr(ENERGY_KEY, 0).coerceIn(0, energy.capacityAsInt))
        inventory.deserialize(input)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt(ENERGY_KEY, energy.stored)
        inventory.serialize(output)
    }

    override fun collectImplicitComponents(components: DataComponentMap.Builder) {
        super.collectImplicitComponents(components)
        components.set(RTechComponents.TIER.get(), tier)
        if (energy.stored > 0) components.set(RTechComponents.ENERGY.get(), energy.stored)
    }

    override fun applyImplicitComponents(components: DataComponentGetter) {
        super.applyImplicitComponents(components)
        components.get(RTechComponents.ENERGY.get())?.let { energy.set(it.coerceIn(0, energy.capacityAsInt)) }
    }

    override fun setBlockState(blockState: BlockState) {
        super.setBlockState(blockState)
        energy.retune(ports(tier))
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        super.preRemoveSideEffects(pos, state)
        level?.let { Containers.dropContents(it, pos, inventory.copyToList()) }
    }

    private companion object {
        const val ENERGY_KEY = "energy"
    }
}
