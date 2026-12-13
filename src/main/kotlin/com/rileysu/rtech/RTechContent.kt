package com.rileysu.rtech

import com.rileysu.rtech.energy.CableBlock
import com.rileysu.rtech.energy.CableEnergyHandler
import com.rileysu.rtech.machine.BatteryBlockEntity
import com.rileysu.rtech.machine.BatteryCraftUpRecipe
import com.rileysu.rtech.machine.BloomeryBlockEntity
import com.rileysu.rtech.machine.CombustionGeneratorBlockEntity
import com.rileysu.rtech.machine.CrusherBlockEntity
import com.rileysu.rtech.machine.ElectricFurnaceBlockEntity
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.machine.MachineBlock
import com.rileysu.rtech.machine.MachineBlockEntity
import com.rileysu.rtech.machine.MachineItem
import com.rileysu.rtech.machine.UpgradeKitItem
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.recipe.MachineRecipeKinds
import com.rileysu.rtech.tool.WrenchItem
import java.util.function.Supplier
import java.util.function.UnaryOperator
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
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

/** One cable as registered: its [tier], block and item. */
class RegisteredCable(val tier: Tier, val block: DeferredBlock<CableBlock>, val item: DeferredItem<BlockItem>)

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

    private val RECIPE_SERIALIZERS: DeferredRegister<RecipeSerializer<*>> =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, RTech.MOD_ID)

    private val registered = mutableListOf<RegisteredMachine<*>>()
    private val cables = mutableListOf<RegisteredCable>()
    private val plainBlocks = mutableListOf<DeferredBlock<Block>>()

    val COMBUSTION_GENERATOR = machine(Machine.COMBUSTION_GENERATOR, ::CombustionGeneratorBlockEntity)
    val ELECTRIC_FURNACE = machine(Machine.ELECTRIC_FURNACE, ::ElectricFurnaceBlockEntity)

    /** Stores network energy at tier 1 (Bronze) and tier 2 (Steel) and charges items (ADR 0023). */
    val BATTERY = machine(Machine.BATTERY, ::BatteryBlockEntity)

    /** Burns furnace fuel to make Bronze from copper, tin and an iron nugget, before there is any energy (Bloomery). */
    val BLOOMERY = machine(Machine.BLOOMERY, ::BloomeryBlockEntity)

    /** Grinds raw ore, raw storage blocks and ore blocks into dust with a chance of a byproduct dust (Crusher). */
    val CRUSHER = machine(Machine.CRUSHER, ::CrusherBlockEntity)

    /** `rtech:battery_craft_up`, which keeps a Battery's energy through its craft-up recipe. */
    val BATTERY_CRAFT_UP: DeferredHolder<RecipeSerializer<*>, RecipeSerializer<BatteryCraftUpRecipe>> =
        RECIPE_SERIALIZERS.register("battery_craft_up", Supplier { BatteryCraftUpRecipe.SERIALIZER })

    /** The tier 1 crafting part every tier 1 machine is built around (ADR 0027). */
    val BRONZE_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("bronze_casing")

    /** The tier 2 crafting part (ADR 0027). */
    val STEEL_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("steel_casing")

    /** Raises a placed machine from tier 1 to tier 2, keeping its contents and energy (ADR 0014). */
    val STEEL_UPGRADE_KIT: DeferredItem<UpgradeKitItem> =
        ITEMS.registerItem("steel_upgrade_kit", { properties -> UpgradeKitItem(properties, Tier.TWO) })

    /** Tin: its ores, raw form, storage blocks, ingot and nugget. Names follow the Material's Texture names (ADR 0018). */
    val TIN_ORE: DeferredBlock<Block> = plainBlock("tin_ore", Blocks.IRON_ORE)
    val DEEPSLATE_TIN_ORE: DeferredBlock<Block> = plainBlock("deepslate_tin_ore", Blocks.DEEPSLATE_IRON_ORE)
    val RAW_TIN_BLOCK: DeferredBlock<Block> = plainBlock(Material.TIN.textureName(Form.RAW_BLOCK), Blocks.RAW_IRON_BLOCK)
    val TIN_BLOCK: DeferredBlock<Block> = plainBlock(Material.TIN.textureName(Form.STORAGE_BLOCK), Blocks.IRON_BLOCK)
    val RAW_TIN: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.TIN.textureName(Form.RAW))
    val TIN_INGOT: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.TIN.textureName(Form.INGOT))
    val TIN_NUGGET: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.TIN.textureName(Form.NUGGET))

    /** Bronze, the tier 1 signature material: its ingot, nugget and storage block (ADR 0018). */
    val BRONZE_INGOT: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.BRONZE.textureName(Form.INGOT))
    val BRONZE_NUGGET: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.BRONZE.textureName(Form.NUGGET))
    val BRONZE_BLOCK: DeferredBlock<Block> = plainBlock(Material.BRONZE.textureName(Form.STORAGE_BLOCK), Blocks.IRON_BLOCK)

    /** Dusts: the Crusher's main outputs and byproducts, which smelt into ingots (ADR 0018). */
    val IRON_DUST: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.IRON.textureName(Form.DUST))
    val COPPER_DUST: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.COPPER.textureName(Form.DUST))
    val GOLD_DUST: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.GOLD.textureName(Form.DUST))
    val TIN_DUST: DeferredItem<Item> = ITEMS.registerSimpleItem(Material.TIN.textureName(Form.DUST))

    /** Every dust. */
    val DUSTS: List<DeferredItem<Item>> get() = listOf(IRON_DUST, COPPER_DUST, GOLD_DUST, TIN_DUST)

    /** Toggles one cable connection and rotates a machine. */
    val WRENCH: DeferredItem<WrenchItem> = ITEMS.registerItem("wrench", ::WrenchItem)

    /** Cables are plain blocks with no block entity, one per tier of their signature material. */
    val BRONZE_CABLE: RegisteredCable = cable(Tier.ONE)
    val STEEL_CABLE: RegisteredCable = cable(Tier.TWO)

    /** Every registered cable. */
    val CABLES: List<RegisteredCable> get() = cables

    /** Every plain block with no block entity, such as ores and storage blocks. */
    val PLAIN_BLOCKS: List<DeferredBlock<Block>> get() = plainBlocks

    /** Every registered machine. */
    val MACHINES: List<RegisteredMachine<*>> get() = registered

    /** Registers everything on the mod event bus. */
    fun register(bus: IEventBus) {
        RTechComponents.REGISTER.register(bus)
        RTechMenus.REGISTER.register(bus)
        BLOCKS.register(bus)
        ITEMS.register(bus)
        BLOCK_ENTITIES.register(bus)
        RECIPE_SERIALIZERS.register(bus)
        MachineRecipeKinds.register(bus)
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

    /** A plain block with its item, made like [copying], a vanilla block of the same hardness and tool. */
    private fun plainBlock(name: String, copying: Block): DeferredBlock<Block> =
        BLOCKS.registerSimpleBlock(name, Supplier { BlockBehaviour.Properties.ofFullCopy(copying) })
            .also { ITEMS.registerSimpleBlockItem(it) }.also(plainBlocks::add)

    private fun cable(tier: Tier): RegisteredCable {
        val block = BLOCKS.registerBlock(
            "${tier.signature.id}_cable",
            { properties -> CableBlock(properties, tier) },
            UnaryOperator { it.strength(CABLE_HARDNESS).sound(SoundType.METAL).noOcclusion() },
        )
        return RegisteredCable(tier, block, ITEMS.registerSimpleBlockItem(block)).also(cables::add)
    }

    @SubscribeEvent
    fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        MACHINES.forEach { it.registerCapabilities(event) }
        event.registerBlock(
            Capabilities.Energy.BLOCK,
            { level, pos, _, _, side -> CableEnergyHandler.of(level, pos, side) },
            *CABLES.map { it.block.get() }.toTypedArray(),
        )
    }

    private const val MACHINE_HARDNESS = 3.5f
    private const val CABLE_HARDNESS = 1.5f
}
