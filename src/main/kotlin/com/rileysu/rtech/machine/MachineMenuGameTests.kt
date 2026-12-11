package com.rileysu.rtech.machine

import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.material.Tier
import io.netty.buffer.Unpooled
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * In-world GameTests for the machine menu: each opens a menu on the server, mirrors what the server would sync
 * into a client menu, and checks energy, progress, slots and shift-clicking.
 */
object MachineMenuGameTests {
    private val POS = BlockPos(0, 0, 0)

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("generator_menu_syncs_energy_burn_and_fuel_slot", 40) { helper ->
            val generator = helper.place(RTechContent.COMBUSTION_GENERATOR, Tier.TWO)
            generator.inventory[CombustionGeneratorBlockEntity.FUEL] = ItemStack(Items.COAL, 3)
            generator.energy.set(12_345)
            val player = helper.makeMockServerPlayerInLevel()

            helper.runAfterDelay(5) {
                val server = generator.openFor(player)
                val client = helper.mirror(server, generator, player)

                helper.assertValueEqual(server.status.energy, generator.energy.stored, "server energy")
                helper.assertTrue(server.status.energy > 0, "energy synced")
                helper.assertValueEqual(client.status, generator.status, "client status")
                helper.assertTrue(client.status.progress.isActive, "burning synced as progress")
                helper.assertValueEqual(client.status.capacity, 40_000, "tier 2 buffer synced")
                helper.assertValueEqual(client.tier, Tier.TWO, "tier")
                helper.assertValueEqual(client.machine, Machine.COMBUSTION_GENERATOR, "machine")
                helper.assertTrue(client.getSlot(CombustionGeneratorBlockEntity.FUEL).item.`is`(Items.COAL), "fuel slot mirrored")
                helper.assertValueEqual(client.getSlot(CombustionGeneratorBlockEntity.FUEL).item.count, 2, "fuel left after one burns")
                helper.assertValueEqual(generator.displayName.string, "Steel Combustion Generator", "title")
                helper.succeed()
            }
        },

        RTechGameTest("furnace_menu_syncs_energy_smelting_progress_and_slots", 120) { helper ->
            val furnace = helper.place(RTechContent.ELECTRIC_FURNACE, Tier.ONE)
            furnace.energy.set(furnace.energy.capacityAsInt)
            furnace.inventory[ElectricFurnaceBlockEntity.INPUT] = ItemStack(Items.RAW_IRON, 2)
            val player = helper.makeMockServerPlayerInLevel()

            helper.runAfterDelay(50) {
                val server = furnace.openFor(player)
                val client = helper.mirror(server, furnace, player)

                helper.assertValueEqual(client.status, furnace.status, "client status")
                helper.assertTrue(client.status.progress.fraction in 0.2f..0.3f, "about 50 of 200 ticks, got ${client.status.progress}")
                helper.assertTrue(client.status.energy < 10_000, "energy spent")
                helper.assertValueEqual(client.getSlot(ElectricFurnaceBlockEntity.INPUT).item.count, 2, "input slot mirrored")
                helper.assertValueEqual(furnace.displayName.string, "Bronze Electric Furnace", "title")
                helper.succeed()
            }
        },

        RTechGameTest("shift_click_moves_fuel_into_the_generator_and_ignores_other_items", 20) { helper ->
            val generator = helper.place(RTechContent.COMBUSTION_GENERATOR, Tier.ONE)
            val player = helper.makeMockServerPlayerInLevel()
            val menu = generator.openFor(player)
            val coal = menu.putInPlayerInventory(ItemStack(Items.COAL, 4))
            menu.quickMoveStack(player, coal)
            helper.assertValueEqual(generator.inventory.stack(CombustionGeneratorBlockEntity.FUEL).count, 4, "coal moved to the fuel slot")

            val dirt = menu.putInPlayerInventory(ItemStack(Items.DIRT, 4))
            menu.quickMoveStack(player, dirt)
            helper.assertTrue(generator.inventory.stack(CombustionGeneratorBlockEntity.FUEL).`is`(Items.COAL), "fuel slot still coal")
            helper.assertValueEqual(player.inventory.countItem(Items.DIRT), 4, "dirt stayed in the player inventory")

            menu.quickMoveStack(player, CombustionGeneratorBlockEntity.FUEL)
            helper.assertValueEqual(generator.inventory.stack(CombustionGeneratorBlockEntity.FUEL).count, 0, "fuel moved back to the player")
            helper.succeed()
        },

        RTechGameTest("battery_menu_charge_slot_takes_energy_items_and_refuses_others", 20) { helper ->
            val battery = helper.place(RTechContent.BATTERY, Tier.ONE)
            val menu = battery.openFor(helper.makeMockServerPlayerInLevel())
            val charge = menu.getSlot(BatteryBlockEntity.CHARGE)

            helper.assertTrue(charge.mayPlace(ItemStack(GameTestEnergyItem.ITEM)), "energy item")
            helper.assertTrue(!charge.mayPlace(ItemStack(Items.DIRT)), "item without energy")
            helper.succeed()
        },

        RTechGameTest("shift_click_moves_smeltables_in_and_output_out_with_experience", 20) { helper ->
            val furnace = helper.place(RTechContent.ELECTRIC_FURNACE, Tier.ONE)
            val player = helper.makeMockServerPlayerInLevel()
            val menu = furnace.openFor(player)

            val iron = menu.putInPlayerInventory(ItemStack(Items.RAW_IRON, 5))
            val dirt = menu.putInPlayerInventory(ItemStack(Items.DIRT, 5))
            menu.quickMoveStack(player, dirt)
            helper.assertValueEqual(furnace.inventory.stack(ElectricFurnaceBlockEntity.INPUT).count, 0, "dirt is not smeltable")
            menu.quickMoveStack(player, iron)
            helper.assertValueEqual(furnace.inventory.stack(ElectricFurnaceBlockEntity.INPUT).count, 5, "raw iron moved to the input slot")

            furnace.inventory[ElectricFurnaceBlockEntity.OUTPUT] = ItemStack(Items.IRON_INGOT, 3)
            val before = player.inventory.countItem(Items.IRON_INGOT)
            menu.quickMoveStack(player, ElectricFurnaceBlockEntity.OUTPUT)
            helper.assertValueEqual(player.inventory.countItem(Items.IRON_INGOT) - before, 3, "ingots moved to the player")
            helper.assertTrue(furnace.inventory.stack(ElectricFurnaceBlockEntity.OUTPUT).isEmpty, "output slot emptied")
            helper.succeed()
        },
    )

    private fun GameTestHelper.place(machine: RegisteredMachine<*>, tier: Tier): MachineBlockEntity {
        setBlock(POS, machine.block.get().defaultBlockState().setValue(MachineBlock.TIER, tier.number))
        return getBlockEntity(POS, MachineBlockEntity::class.java)
    }

    private fun MachineBlockEntity.openFor(player: ServerPlayer): MachineMenu = createMenu(1, player.inventory, player) as MachineMenu

    /** The client menu for [server]: built from the opened position, then given the status words and slots a sync sends. */
    private fun GameTestHelper.mirror(server: MachineMenu, machine: MachineBlockEntity, player: ServerPlayer): MachineMenu {
        val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), getLevel().registryAccess())
        buffer.writeBlockPos(machine.blockPos)
        val client = MachineMenu.onClient(1, player.inventory, buffer)
        repeat(MachineStatus.WORDS) { client.setData(it, server.status.word(it).toShort().toInt()) }
        server.slots.forEach { client.getSlot(it.index).set(it.item.copy()) }
        return client
    }

    /** Puts [stack] in a free player main inventory slot and returns the slot's menu index. */
    private fun MachineMenu.putInPlayerInventory(stack: ItemStack): Int {
        val slot = slots.drop(SlotLayout(inputs = 1, outputs = 1).size).first { !it.hasItem() }
        slot.set(stack)
        return slot.index
    }
}
