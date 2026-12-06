package com.rileysu.rtech.machine

import com.rileysu.rtech.RTech
import java.util.function.Consumer
import java.util.function.Supplier
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.RegisterEvent

/**
 * GameTests for the shared server-authoritative machine menu (spec #48 test seam): a test opens
 * each machine's menu on the server and checks synced energy, progress and slots; shift-clicking
 * moves fuel/smeltable items into the right slot and output into the player inventory.
 */
@EventBusSubscriber(modid = RTech.MOD_ID)
class MachineMenuGameTests {

    companion object {
        private val EMPTY_ENVIRONMENT = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "machine_menu_empty")
        private val MINECRAFT_EMPTY = Identifier.withDefaultNamespace("empty")

        private data class MenuTest(val id: Identifier, val fn: Consumer<GameTestHelper>)

        private val TESTS: List<MenuTest> = listOf(
            MenuTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_menu_syncs"), Consumer(::combustionGeneratorMenuSyncs)),
            MenuTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "electric_furnace_menu_syncs"), Consumer(::electricFurnaceMenuSyncs)),
            MenuTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "combustion_generator_shift_click_fuel"), Consumer(::combustionGeneratorShiftClickFuel)),
            MenuTest(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "electric_furnace_shift_click"), Consumer(::electricFurnaceShiftClick)),
        )

        @JvmStatic
        @SubscribeEvent
        fun registerTestFunctions(event: RegisterEvent) {
            for (test in TESTS) event.register(Registries.TEST_FUNCTION, test.id, Supplier { test.fn })
        }

        @JvmStatic
        @SubscribeEvent
        fun registerGameTests(event: RegisterGameTestsEvent) {
            val environment = event.registerEnvironment(EMPTY_ENVIRONMENT)
            for (test in TESTS) {
                event.registerTest(test.id, FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, test.id), TestData(environment, MINECRAFT_EMPTY, 2400, 1, true)))
            }
        }

        private val COMBUSTION_GENERATOR = BlockPos(1, 1, 1)
        private val ELECTRIC_FURNACE = BlockPos(1, 1, 1)

        // ---- synced energy + progress + slots --------------------------------------

        /** Opens the Combustion Generator menu on the server; checks synced energy, progress, slots. */
        fun combustionGeneratorMenuSyncs(helper: GameTestHelper) {
            helper.setBlock(COMBUSTION_GENERATOR, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            val be = helper.getBlockEntity(COMBUSTION_GENERATOR, CombustionGeneratorBlockEntity::class.java)
            be.energy.set(4_000)
            // one fuel item; run one tick to start burning
            be.setItem(CombustionGeneratorBlockEntity.INPUT_SLOT, ItemStack(Items.COAL, 1))
            val player = helper.makeMockServerPlayerInLevel()
            helper.runAfterDelay(2) {
                player.openMenu(be)
                val menu = player.containerMenu
                helper.assertTrue(menu is CombustionGeneratorMenu, "expected CombustionGeneratorMenu, got ${menu::class.java.simpleName}")
                menu as CombustionGeneratorMenu
                // synced energy
                helper.assertTrue(menu.energy == be.energy.amount, "synced energy ${menu.energy} != block ${be.energy.amount}")
                helper.assertTrue(menu.energyCapacity == 10_000, "capacity ${menu.energyCapacity}")
                // synced progress + flame
                helper.assertTrue(menu.isLit, "burning; isLit")
                helper.assertTrue(menu.maxProgress == be.maxProgress && menu.maxProgress > 0, "maxProgress ${menu.maxProgress}")
                helper.assertTrue(menu.progress >= 0, "progress ${menu.progress}")
                helper.assertTrue(menu.litTotal == menu.maxProgress, "litTotal ${menu.litTotal} maxProgress ${menu.maxProgress}")
                // synced slots: one fuel slot + 27 inventory + 9 hotbar
                helper.assertTrue(menu.machineSlotCount == 1, "combustion generator has a fuel slot; ${menu.machineSlotCount}")
                helper.assertTrue(menu.slots.size == 1 + 36, "1 machine + 36 player slots; ${menu.slots.size}")
                helper.succeed()
            }
        }

        /** Opens the Electric Furnace menu on the server; checks synced energy, progress, slots. */
        fun electricFurnaceMenuSyncs(helper: GameTestHelper) {
            helper.setBlock(ELECTRIC_FURNACE, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val be = helper.getBlockEntity(ELECTRIC_FURNACE, ElectricFurnaceBlockEntity::class.java)
            be.energy.set(10_000)
            be.setItem(ElectricFurnaceBlockEntity.INPUT_SLOT, ItemStack(Items.RAW_IRON, 1))
            val player = helper.makeMockServerPlayerInLevel()
            helper.runAfterDelay(11) {
                player.openMenu(be)
                val menu = player.containerMenu
                helper.assertTrue(menu is ElectricFurnaceMenu, "expected ElectricFurnaceMenu, got ${menu::class.java.simpleName}")
                menu as ElectricFurnaceMenu
                // synced energy
                helper.assertTrue(menu.energy == be.energy.amount, "synced energy ${menu.energy} != block ${be.energy.amount}")
                helper.assertTrue(menu.energyCapacity == 10_000, "capacity ${menu.energyCapacity}")
                // synced progress: smelting underway, not complete
                helper.assertTrue(menu.maxProgress == 200, "tier-1 200 ticks; ${menu.maxProgress}")
                helper.assertTrue(menu.progress in 1 until 200, "progress ${menu.progress}")
                helper.assertTrue(menu.progress == be.progress, "synced progress ${menu.progress} != block ${be.progress}")
                // synced slots: input + output + 36 player
                helper.assertTrue(menu.machineSlotCount == 2, "input + output; ${menu.machineSlotCount}")
                helper.assertTrue(menu.slots.size == 2 + 36, "2 machine + 36 player slots; ${menu.slots.size}")
                helper.assertTrue(menu.slots[ElectricFurnaceMenu.OUTPUT_SLOT_IN_MENU].item.isEmpty, "output empty")
                helper.assertTrue(menu.slots[0].item.`is`(Items.RAW_IRON), "input raw iron; ${menu.slots[0].item}")
                helper.assertTrue(menu.menuOutputSlot == ElectricFurnaceMenu.OUTPUT_SLOT_IN_MENU, "output slot index")
                helper.succeed()
            }
        }

        // ---- shift-click ---------------------------------------------------------

        /** Shift-clicking fuel in the player inventory moves it into the Combustion Generator fuel slot. */
        fun combustionGeneratorShiftClickFuel(helper: GameTestHelper) {
            helper.setBlock(COMBUSTION_GENERATOR, RTech.COMBUSTION_GENERATOR_BLOCK.get().defaultBlockState())
            val be = helper.getBlockEntity(COMBUSTION_GENERATOR, CombustionGeneratorBlockEntity::class.java)
            val player = helper.makeMockServerPlayerInLevel()
            player.openMenu(be)
            val menu = player.containerMenu as CombustionGeneratorMenu
            val playerSlot = menu.machineSlotCount // first player-inventory slot in menu
            menu.slots[playerSlot].set(ItemStack(Items.COAL, 8))
            menu.quickMoveStack(player, playerSlot)
            helper.assertTrue(menu.slots[CombustionGeneratorBlockEntity.INPUT_SLOT].item.`is`(Items.COAL), "fuel moved to fuel slot; ${menu.slots[0].item}")
            helper.assertTrue(menu.slots[CombustionGeneratorBlockEntity.INPUT_SLOT].item.count == 8, "count 8; ${menu.slots[0].item.count}")
            // shift-clicking non-fuel does not enter the fuel slot
            menu.slots[playerSlot].set(ItemStack(Items.IRON_INGOT, 4))
            menu.quickMoveStack(player, playerSlot)
            helper.assertTrue(menu.slots[CombustionGeneratorBlockEntity.INPUT_SLOT].item.`is`(Items.COAL), "non-fuel not in fuel slot")
            helper.succeed()
        }

        /** Shift-clicking smeltable -> input; output -> player inventory. */
        fun electricFurnaceShiftClick(helper: GameTestHelper) {
            helper.setBlock(ELECTRIC_FURNACE, RTech.ELECTRIC_FURNACE_BLOCK.get().defaultBlockState())
            val be = helper.getBlockEntity(ELECTRIC_FURNACE, ElectricFurnaceBlockEntity::class.java)
            val player = helper.makeMockServerPlayerInLevel()
            player.openMenu(be)
            val menu = player.containerMenu as ElectricFurnaceMenu
            val playerSlot = menu.machineSlotCount
            // smeltable -> input slot
            menu.slots[playerSlot].set(ItemStack(Items.RAW_IRON, 3))
            menu.quickMoveStack(player, playerSlot)
            helper.assertTrue(menu.slots[ElectricFurnaceBlockEntity.INPUT_SLOT].item.`is`(Items.RAW_IRON), "smeltable moved to input; ${menu.slots[0].item}")
            helper.assertTrue(menu.slots[ElectricFurnaceBlockEntity.INPUT_SLOT].item.count == 3, "count 3")
            // output -> player inventory
            val outputSlot = menu.menuOutputSlot
            menu.slots[outputSlot].set(ItemStack(Items.IRON_INGOT, 2))
            val beforePlayer = countInPlayer(player, Items.IRON_INGOT)
            menu.quickMoveStack(player, outputSlot)
            helper.assertTrue(menu.slots[outputSlot].item.isEmpty, "output cleared; ${menu.slots[outputSlot].item}")
            helper.assertTrue(countInPlayer(player, Items.IRON_INGOT) == beforePlayer + 2, "output moved to player inventory")
            helper.succeed()
        }

        private fun countInPlayer(player: Player, item: net.minecraft.world.item.Item): Int {
            var count = 0
            for (i in 0 until player.inventory.containerSize) if (player.inventory.getItem(i).`is`(item)) count += player.inventory.getItem(i).count
            return count
        }
    }
}
