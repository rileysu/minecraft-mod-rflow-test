package com.rileysu.rtech

import com.rileysu.rtech.battery.BatteryBlock
import com.rileysu.rtech.battery.BatteryBlockEntity
import com.rileysu.rtech.battery.BatteryBlockItem
import com.rileysu.rtech.battery.BatteryMenu
import com.rileysu.rtech.battery.BatteryUpgradeRecipe
import com.rileysu.rtech.battery.TestEnergyItem
import com.rileysu.rtech.cable.CableBlock
import com.rileysu.rtech.cable.CableEnergy
import com.rileysu.rtech.cable.CableNetworks
import com.rileysu.rtech.cable.CableTier
import com.rileysu.rtech.machine.CombustionGeneratorBlock
import com.rileysu.rtech.machine.CombustionGeneratorMenu
import com.rileysu.rtech.machine.ElectricFurnaceMenu
import com.rileysu.rtech.machine.CombustionGeneratorBlockEntity
import com.rileysu.rtech.machine.ElectricFurnaceBlock
import com.rileysu.rtech.machine.ElectricFurnaceBlockEntity
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.machine.MachineBlockEntity
import com.rileysu.rtech.machine.MachineBlockItem
import com.rileysu.rtech.machine.UpgradeKitItem
import com.rileysu.rtech.material.Tier
import com.rileysu.rtech.wrench.WrenchItem
import java.util.function.Supplier
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.util.ExtraCodecs
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.ShapelessRecipe
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredItem
import net.neoforged.neoforge.registries.DeferredRegister
import thedarkcolour.kotlinforforge.neoforge.KotlinModLoadingContext

/** RTech mod entry point. KotlinForForge instantiates this Kotlin `object`. */
@Mod(RTech.MOD_ID)
object RTech {
    /** The single source of the mod id; metadata and runs read `rtech`. */
    const val MOD_ID = "rtech"

    private val eventBus: IEventBus = KotlinModLoadingContext.get().getKEventBus()

    // ---- registries -------------------------------------------------------------

    /** Blocks (machines + parts). */
    val BLOCKS: DeferredRegister.Blocks = DeferredRegister.createBlocks(MOD_ID)

    /** Items (machine items + parts). */
    val ITEMS: DeferredRegister.Items = DeferredRegister.createItems(MOD_ID)

    /** Block entities (machines). */
    val BLOCK_ENTITIES: DeferredRegister<BlockEntityType<*>> =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID)

    /** Menu types for server-authoritative machine screens (spec #48). */
    val MENUS: DeferredRegister<MenuType<*>> = DeferredRegister.create(Registries.MENU, MOD_ID)

    /** Recipe serializers (the Battery craft-up keeps energy, ADR 0011). */
    val RECIPE_SERIALIZERS: DeferredRegister<RecipeSerializer<*>> =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID)

    /** Data component types; `rtech:tier`, `rtech:energy`, ... (ADR 0014, ADR 0008). */
    val DATA_COMPONENTS: DeferredRegister.DataComponents =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID)

    // ---- data components --------------------------------------------------------

    /** `rtech:tier`: a machine's current tier on the item + blockentity, `Tier`, persistent + synced. */
    val TIER: DeferredHolder<DataComponentType<*>, DataComponentType<Tier>> = DATA_COMPONENTS.registerComponentType("tier") { builder ->
        builder.persistent(Tier.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(Tier.CODEC))
    }

    /** `rtech:energy`: stored FE carried on a dropped machine item / blockentity, persistent + synced. */
    val ENERGY: DeferredHolder<DataComponentType<*>, DataComponentType<Int>> = DATA_COMPONENTS.registerComponentType("energy") { builder ->
        builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    }

    // ---- machine blocks + items + block entities --------------------------------

    /** The tier-1 Combustion Generator block. */
    val COMBUSTION_GENERATOR_BLOCK: DeferredBlock<CombustionGeneratorBlock> =
        BLOCKS.registerBlock(Machine.COMBUSTION_GENERATOR.id, { props -> CombustionGeneratorBlock(props, { COMBUSTION_GENERATOR_ENTITY.get() }) }, java.util.function.UnaryOperator { machineProps() })

    /** The tier-1 Electric Furnace block. */
    val ELECTRIC_FURNACE_BLOCK: DeferredBlock<ElectricFurnaceBlock> =
        BLOCKS.registerBlock(Machine.ELECTRIC_FURNACE.id, { props -> ElectricFurnaceBlock(props, { ELECTRIC_FURNACE_ENTITY.get() }) }, java.util.function.UnaryOperator { machineProps() })

    /** Combustion Generator block entity. */
    val COMBUSTION_GENERATOR_ENTITY: DeferredHolder<BlockEntityType<*>, BlockEntityType<CombustionGeneratorBlockEntity>> =
        BLOCK_ENTITIES.register(Machine.COMBUSTION_GENERATOR.id, java.util.function.Supplier {
            BlockEntityType(
                { pos, state -> CombustionGeneratorBlockEntity(COMBUSTION_GENERATOR_ENTITY.get(), pos, state) },
                COMBUSTION_GENERATOR_BLOCK.get(),
            )
        })

    /** Electric Furnace block entity. */
    val ELECTRIC_FURNACE_ENTITY: DeferredHolder<BlockEntityType<*>, BlockEntityType<ElectricFurnaceBlockEntity>> =
        BLOCK_ENTITIES.register(Machine.ELECTRIC_FURNACE.id, java.util.function.Supplier {
            BlockEntityType(
                { pos, state -> ElectricFurnaceBlockEntity(ELECTRIC_FURNACE_ENTITY.get(), pos, state) },
                ELECTRIC_FURNACE_BLOCK.get(),
            )
        })

    /** Combustion Generator item; `rtech:tier` component, "<signature> Combustion Generator". */
    val COMBUSTION_GENERATOR_ITEM: DeferredItem<MachineBlockItem> = machineItem(COMBUSTION_GENERATOR_BLOCK, Machine.COMBUSTION_GENERATOR)

    /** Electric Furnace item; `rtech:tier` component, "<signature> Electric Furnace". */
    val ELECTRIC_FURNACE_ITEM: DeferredItem<MachineBlockItem> = machineItem(ELECTRIC_FURNACE_BLOCK, Machine.ELECTRIC_FURNACE)

    /** Bronze Casing crafting part, made from 8 Bronze Ingots in a ring (ADR 0027). */
    val BRONZE_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("bronze_casing")

    /** Bronze Ingot material item (`c:ingots/bronze`, ADR 0008, ADR 0010); casing + machine input. */
    val BRONZE_INGOT: DeferredItem<Item> = ITEMS.registerSimpleItem("bronze_ingot")

    /** Tin Ingot material item (`c:ingots/tin`, ADR 0008, ADR 0010); electric-furnace input. */
    val TIN_INGOT: DeferredItem<Item> = ITEMS.registerSimpleItem("tin_ingot")

    /** Shared Combustion Generator menu. */
    val COMBUSTION_GENERATOR_MENU: DeferredHolder<MenuType<*>, MenuType<CombustionGeneratorMenu>> =
        MENUS.register(Machine.COMBUSTION_GENERATOR.id, Supplier {
            IMenuTypeExtension.create { containerId, inventory, _ -> CombustionGeneratorMenu(containerId, inventory) }
        })

    /** Shared Electric Furnace menu. */
    val ELECTRIC_FURNACE_MENU: DeferredHolder<MenuType<*>, MenuType<ElectricFurnaceMenu>> =
        MENUS.register(Machine.ELECTRIC_FURNACE.id, Supplier {
            IMenuTypeExtension.create { containerId, inventory, _ -> ElectricFurnaceMenu(containerId, inventory) }
        })

    /** Steel Ingot material item (`c:ingots/steel`, ADR 0008, ADR 0010); Steel Cable + tier-2 casing/kit input. */
    val STEEL_INGOT: DeferredItem<Item> = ITEMS.registerSimpleItem("steel_ingot")

    /** Steel Casing crafting part, made from 8 Steel Ingots in a ring (ADR 0027, tier 2). */
    val STEEL_CASING: DeferredItem<Item> = ITEMS.registerSimpleItem("steel_casing")

    /** Steel Upgrade Kit; raises a placed machine one tier to tier 2 on the server (ADR 0014, Upgrade Kit). */
    val STEEL_UPGRADE_KIT: DeferredItem<UpgradeKitItem> =
        ITEMS.registerItem("steel_upgrade_kit") { props -> UpgradeKitItem(props, Tier.TWO) }

    // ---- battery blocks + items + block entities (ADR 0011, Battery) ------------

    /** The tier-1 Bronze Battery block: 100,000 FE, 128 FE/t per face on every face. */
    val BRONZE_BATTERY_BLOCK: DeferredBlock<BatteryBlock> =
        BLOCKS.registerBlock("bronze_battery", { props -> BatteryBlock(props, Tier.ONE, { BRONZE_BATTERY_ENTITY.get() }) }, java.util.function.UnaryOperator { machineProps() })

    /** The tier-2 Steel Battery block: 400,000 FE, 512 FE/t per face on every face. */
    val STEEL_BATTERY_BLOCK: DeferredBlock<BatteryBlock> =
        BLOCKS.registerBlock("steel_battery", { props -> BatteryBlock(props, Tier.TWO, { STEEL_BATTERY_ENTITY.get() }) }, java.util.function.UnaryOperator { machineProps() })

    /** Bronze Battery block entity. */
    val BRONZE_BATTERY_ENTITY: DeferredHolder<BlockEntityType<*>, BlockEntityType<BatteryBlockEntity>> =
        BLOCK_ENTITIES.register("bronze_battery", java.util.function.Supplier {
            BlockEntityType(
                { pos, state -> BatteryBlockEntity(BRONZE_BATTERY_ENTITY.get(), pos, state) },
                BRONZE_BATTERY_BLOCK.get(),
            )
        })

    /** Steel Battery block entity. */
    val STEEL_BATTERY_ENTITY: DeferredHolder<BlockEntityType<*>, BlockEntityType<BatteryBlockEntity>> =
        BLOCK_ENTITIES.register("steel_battery", java.util.function.Supplier {
            BlockEntityType(
                { pos, state -> BatteryBlockEntity(STEEL_BATTERY_ENTITY.get(), pos, state) },
                STEEL_BATTERY_BLOCK.get(),
            )
        })

    /** Bronze Battery item; `rtech:tier` + `rtech:energy` components, "Bronze Battery". */
    val BRONZE_BATTERY_ITEM: DeferredItem<BatteryBlockItem> =
        ITEMS.registerItem("bronze_battery") { props -> BatteryBlockItem(BRONZE_BATTERY_BLOCK.get(), props, Tier.ONE) }

    /** Steel Battery item; `rtech:tier` + `rtech:energy` components, "Steel Battery". */
    val STEEL_BATTERY_ITEM: DeferredItem<BatteryBlockItem> =
        ITEMS.registerItem("steel_battery") { props -> BatteryBlockItem(STEEL_BATTERY_BLOCK.get(), props, Tier.TWO) }

    /** Shared Battery menu (spec #48 shared layout + charge slot, ADR 0023). */
    val BATTERY_MENU: DeferredHolder<MenuType<*>, MenuType<BatteryMenu>> =
        MENUS.register("battery", Supplier {
            IMenuTypeExtension.create { containerId, inventory, _ -> BatteryMenu(containerId, inventory) }
        })

    /** A minimal energy-storing item for the charge-slot GameTests (ADR 0023); not a real tool. */
    val TEST_ENERGY_ITEM: DeferredItem<TestEnergyItem> =
        ITEMS.registerItem("test_energy") { props -> TestEnergyItem(props) }

    /** The Steel Battery craft-up recipe serializer; keeps the Bronze Battery's energy (ADR 0011). */
    val BATTERY_UPGRADE_SERIALIZER: DeferredHolder<RecipeSerializer<*>, RecipeSerializer<BatteryUpgradeRecipe>> =
        RECIPE_SERIALIZERS.register("battery_upgrade", Supplier {
            val codec: com.mojang.serialization.MapCodec<BatteryUpgradeRecipe> = BatteryUpgradeRecipe.CODEC
            val stream: net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, BatteryUpgradeRecipe> = BatteryUpgradeRecipe.STREAM_CODEC
            RecipeSerializer<BatteryUpgradeRecipe>(codec, stream)
        })

    // ---- cable blocks + items (ADR 0028) ----------------------------------------

    /** Bronze Cable block: 128 FE/t per connection; plain block, no block entity. */
    val BRONZE_CABLE_BLOCK: DeferredBlock<CableBlock> =
        BLOCKS.registerBlock(CableTier.BRONZE.id, { props -> CableBlock(props, CableTier.BRONZE) }, java.util.function.UnaryOperator { cableProps() })

    /** Steel Cable block: 512 FE/t per connection; plain block, no block entity. */
    val STEEL_CABLE_BLOCK: DeferredBlock<CableBlock> =
        BLOCKS.registerBlock(CableTier.STEEL.id, { props -> CableBlock(props, CableTier.STEEL) }, java.util.function.UnaryOperator { cableProps() })

    /** Bronze Cable item; places [BRONZE_CABLE_BLOCK], named "Bronze Cable". */
    val BRONZE_CABLE_ITEM: DeferredItem<Item> = cableItem(CableTier.BRONZE, BRONZE_CABLE_BLOCK)

    /** Steel Cable item; places [STEEL_CABLE_BLOCK], named "Steel Cable". */
    val STEEL_CABLE_ITEM: DeferredItem<Item> = cableItem(CableTier.STEEL, STEEL_CABLE_BLOCK)

    // ---- Wrench (spec #48, glossary) --------------------------------------------

    /** The Wrench: toggles a cable connection and rotates a machine on the server (ADR 0028, Wrench). */
    val WRENCH: DeferredItem<WrenchItem> =
        ITEMS.registerItem("wrench") { props -> WrenchItem(props.stacksTo(1)) }

    init {
        BLOCKS.register(eventBus)
        MENUS.register(eventBus)
        ITEMS.register(eventBus)
        BLOCK_ENTITIES.register(eventBus)
        DATA_COMPONENTS.register(eventBus)
        RECIPE_SERIALIZERS.register(eventBus)
        eventBus.addListener(::registerCapabilities)
        // per-level Energy network manager: level tick + chunk listeners on the game bus (ADR 0028)
        CableNetworks.init()
    }

    /** Registers `Capabilities.Energy.BLOCK` + `Capabilities.Item.BLOCK` for both machines and both Batteries. */
    fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        val machineTypes = listOf(COMBUSTION_GENERATOR_ENTITY, ELECTRIC_FURNACE_ENTITY)
        for (type in machineTypes) {
            event.registerBlockEntity(Capabilities.Energy.BLOCK, type.get()) { be: MachineBlockEntity, _ -> be.energy }
            event.registerBlockEntity(Capabilities.Item.BLOCK, type.get()) { be: MachineBlockEntity, side -> be.itemHandlerFor(side) }
        }
        // Batteries: energy on every face (storage), the charge-slot inventory through Items (ADR 0011, ADR 0023)
        val batteryTypes = listOf(BRONZE_BATTERY_ENTITY, STEEL_BATTERY_ENTITY)
        for (type in batteryTypes) {
            event.registerBlockEntity(Capabilities.Energy.BLOCK, type.get()) { be: BatteryBlockEntity, _ -> be.energy }
            event.registerBlockEntity(Capabilities.Item.BLOCK, type.get()) { be: BatteryBlockEntity, _ -> be.itemHandler }
        }
        // the charge-slot test item exposes an energy buffer the Battery fills (ADR 0023)
        event.registerItem(
            Capabilities.Energy.ITEM,
            { _, access -> TestEnergyItem.handler(access) },
            TEST_ENERGY_ITEM.get(),
        )
        // every cable face exposes an EnergyHandler that feeds its network (ADR 0028)
        for (tier in CableTier.entries) {
            val block = if (tier == CableTier.BRONZE) BRONZE_CABLE_BLOCK.get() else STEEL_CABLE_BLOCK.get()
            event.registerBlock(
                Capabilities.Energy.BLOCK,
                { level, pos, _, _, _ -> CableEnergy(level, pos, tier.connectionLimit) },
                block,
            )
        }
    }

    // ---- helpers ----------------------------------------------------------------

    private fun machineProps(): BlockBehaviour.Properties =
        BlockBehaviour.Properties.of()
            .strength(3.5f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()

    private fun machineItem(block: Supplier<out Block>, machine: Machine): DeferredItem<MachineBlockItem> =
        ITEMS.registerItem(machine.id) { props ->
            MachineBlockItem(block.get(), props.component(TIER.get(), machine.firstTier), machine)
        }

    private fun cableProps(): BlockBehaviour.Properties =
        BlockBehaviour.Properties.of()
            .strength(2.0f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()

    private fun cableItem(tier: CableTier, block: Supplier<out Block>): DeferredItem<Item> =
        ITEMS.registerItem(tier.id) { props -> BlockItem(block.get(), props) }
}
