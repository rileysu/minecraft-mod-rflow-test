package com.rileysu.rtech.material

import com.rileysu.rtech.RTechContent
import com.rileysu.rtech.RTechGameTest
import com.rileysu.rtech.machine.craft
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/** In-world GameTests for Bronze: its ingot, nugget and storage block, their tags and what Bronze Ingots craft. */
object BronzeGameTests {
    private val INGOT get() = MaterialContent[Material.BRONZE, Form.INGOT].item.get()
    private val BLOCK get() = MaterialContent[Material.BRONZE, Form.STORAGE_BLOCK].block.asItem()

    val ALL: List<RTechGameTest> = listOf(
        RTechGameTest("bronze_items_and_block_carry_their_common_tags", 20) { helper ->
            mapOf(
                "ingots/bronze" to INGOT,
                "nuggets/bronze" to MaterialContent[Material.BRONZE, Form.NUGGET].item.get(),
                "storage_blocks/bronze" to BLOCK,
            ).forEach { (path, item) ->
                val tag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path))
                helper.assertTrue(ItemStack(item).`is`(tag), "$item is in c:$path")
            }
            val blockTag = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "storage_blocks/bronze"))
            helper.assertTrue(MaterialContent[Material.BRONZE, Form.STORAGE_BLOCK].block.get().defaultBlockState().`is`(blockTag), "Block of Bronze is in c:storage_blocks/bronze")
            helper.assertTrue(MaterialContent[Material.BRONZE, Form.STORAGE_BLOCK].block.get().defaultBlockState().`is`(BlockTags.BEACON_BASE_BLOCKS), "Block of Bronze is a beacon base")
            helper.succeed()
        },

        RTechGameTest("bronze_packs_and_unpacks_9_to_1", 20) { helper ->
            listOf(
                Triple(MaterialContent[Material.BRONZE, Form.NUGGET].item.get(), INGOT, "nuggets to an ingot"),
                Triple(INGOT, BLOCK, "ingots to a block"),
            ).forEach { (small, big, what) ->
                val pack = helper.craft(List(9) { ItemStack(small) })
                helper.assertTrue(pack.`is`(big) && pack.count == 1, "9 $what, got $pack")
                val unpack = helper.craft(listOf(ItemStack(big)))
                helper.assertTrue(unpack.`is`(small) && unpack.count == 9, "1 block back to 9, got $unpack")
            }
            helper.succeed()
        },

        RTechGameTest("bronze_ingots_craft_the_casing_the_cable_the_wrench_and_every_tier_1_machine", 20) { helper ->
            val ingot = ItemStack(INGOT)
            val ring = List(9) { if (it == 4) ItemStack.EMPTY else ingot }
            helper.craft(ring).let { helper.assertTrue(it.`is`(RTechContent.BRONZE_CASING.get()) && it.count == 2, "2 casings, got $it") }
            helper.craft(List(3) { ingot }).let { helper.assertTrue(it.`is`(RTechContent.BRONZE_CABLE.item.get()) && it.count == 6, "6 cables, got $it") }
            helper.craft(listOf(ingot, ItemStack.EMPTY, ingot, ItemStack.EMPTY, ingot)).let { helper.assertTrue(it.`is`(RTechContent.WRENCH.get()), "wrench, got $it") }

            val casing = ItemStack(RTechContent.BRONZE_CASING.get())
            val furnace = ItemStack(Items.FURNACE)
            val copper = List(2) { ItemStack(Items.COPPER_INGOT) }
            helper.craft(listOf(casing, furnace) + copper).let { helper.assertTrue(it.`is`(RTechContent.COMBUSTION_GENERATOR.item.get()), "combustion generator, got $it") }
            val tin = ItemStack(MaterialContent[Material.TIN, Form.INGOT].item.get())
            helper.craft(listOf(casing, furnace) + copper + tin).let { helper.assertTrue(it.`is`(RTechContent.ELECTRIC_FURNACE.item.get()), "electric furnace, got $it") }
            helper.craft(listOf(casing) + List(4) { ItemStack(Items.COPPER_INGOT) } + List(4) { tin }).let { helper.assertTrue(it.`is`(RTechContent.BATTERY.item.get()), "battery, got $it") }
            helper.succeed()
        },
    )
}
