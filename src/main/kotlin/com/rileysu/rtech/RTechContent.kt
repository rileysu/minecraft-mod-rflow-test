package com.rileysu.rtech

import com.rileysu.rtech.machine.CombustionGeneratorBlockEntity
import com.rileysu.rtech.machine.ElectricFurnaceBlockEntity
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.machine.MachineBlock
import com.rileysu.rtech.machine.MachineBlockEntity
import com.rileysu.rtech.machine.MachineItem
import com.rileysu.rtech.machine.UpgradeKitItem
import com.rileysu.rtech.material.Tier
import java.util.function.Supplier
import java.util.function.UnaryOperator
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.bus.api.IEventBus
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredItem
import net.neoforged.neoforge.registries.DeferredRegister

/** One [Machine] as registered: its block, its item and the block entity type that runs it. */
class RegisteredMachine<BE : MachineBlockEntity>(
    val machine: Machine,
    val block: DeferredBlock<MachineBlock>,
    val item: DeferredItem<MachineItem>,
    val blockEntityType: DeferredHolder<BlockEntityType<*>, BlockEntityType<BE>>,
) {
    /** Exposes the machine's energy and items through NeoForge capabilities (ADR 0008). */
    internal fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, blockEntityType.get()) { entity, side -> entity.energyHandler(side) }
        event.registerBlockEntity(Capabilities.Item.BLOCK, blockEntityType.get()) { entity, side -> entity.itemHandler(side) }
    }
}

/**
 * What RTech registers. A new machine is one [machine] line: its block, item, block entity type and
 * capabilities all come from the shared machine base.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
object RTechContent {
    private val BLOCKS: DeferredRegister.Blocks = DeferredRegister.createBlocks(RTech.MOD_ID)
    private val ITEMS: DeferredRegister.Items = DeferredRegister.createItems(RTech.MOD_ID)
    private val BLOCK_ENTITIES: DeferredRegister<BlockEntityType<*>> =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RTech.MOD_ID)

    private val registered = mutableListOf<RegisteredMachine<*>>()

    val COMBUSTION_GENERATOR = machine(Machine.COMBUSTION_GENERATOR, ::CombustionGeneratorBlockEntity)
    val ELECTRIC_FURNACE = machine(Machine.ELECTRIC_FURNACE, ::ElectricFurnaceBlockEntity)

    /** The tier 1 crafting part every tier 1 machine is built around (ADR 0027). */
    val BRONZE_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("bronze_casing")

    /** The tier 2 crafting part (ADR 0027). */
    val STEEL_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("steel_casing")

    /** Raises a placed machine from tier 1 to tier 2, keeping its contents and energy (ADR 0014). */
    val STEEL_UPGRADE_KIT: DeferredItem<UpgradeKitItem> =
        ITEMS.registerItem("steel_upgrade_kit", { properties -> UpgradeKitItem(properties, Tier.TWO) })

    /** Every registered machine. */
    val MACHINES: List<RegisteredMachine<*>> get() = registered

    /** Registers everything on the mod event bus. */
    fun register(bus: IEventBus) {
        RTechComponents.REGISTER.register(bus)
        RTechMenus.REGISTER.register(bus)
        BLOCKS.register(bus)
        ITEMS.register(bus)
        BLOCK_ENTITIES.register(bus)
    }

    private fun <BE : MachineBlockEntity> machine(
        machine: Machine,
        create: (BlockEntityType<*>, BlockPos, BlockState) -> BE,
    ): RegisteredMachine<BE> {
        lateinit var type: DeferredHolder<BlockEntityType<*>, BlockEntityType<BE>>
        val block = BLOCKS.registerBlock(
            machine.id,
            { properties -> MachineBlock(properties, machine) { type.get() } },
            UnaryOperator { it.strength(MACHINE_HARDNESS).requiresCorrectToolForDrops().sound(SoundType.METAL) },
        )
        val item = ITEMS.registerItem(
            machine.id,
            { properties -> MachineItem(block.get(), properties) },
            UnaryOperator { it.useBlockDescriptionPrefix().component(RTechComponents.TIER.get(), machine.tiers.start) },
        )
        type = BLOCK_ENTITIES.register(machine.id, Supplier {
            BlockEntityType(BlockEntityType.BlockEntitySupplier { pos, state -> create(type.get(), pos, state) }, setOf(block.get()))
        })
        return RegisteredMachine(machine, block, item, type).also(registered::add)
    }

    @SubscribeEvent
    fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        MACHINES.forEach { it.registerCapabilities(event) }
    }

    private const val MACHINE_HARDNESS = 3.5f
}
