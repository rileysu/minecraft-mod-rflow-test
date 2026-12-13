package com.rileysu.rtech.material

import com.rileysu.rtech.RTech
import java.util.function.Supplier
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredItem
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * Every item and block of every [Material] [Form] (ADR 0018): one [Piece] for each form a material with
 * [Material.hasContent] lists in [Material.forms]. Adding a form to a material registers it, and the datagen
 * providers read the pieces for names, tags, models, loot and recipes, so none of them list material items by hand.
 *
 * Names follow the Form's texture name, eg `tin_ingot`, and a block is made like a vanilla iron block of the same
 * hardness and tool.
 */
object MaterialContent {
    private val BLOCKS: DeferredRegister.Blocks = DeferredRegister.createBlocks(RTech.MOD_ID)
    private val ITEMS: DeferredRegister.Items = DeferredRegister.createItems(RTech.MOD_ID)

    /** The stone an ore sits in, which has its own vanilla block to copy and its own name. */
    enum class OreBase(val namePrefix: String, val displayPrefix: String, val texture: String, val copying: Block) {
        STONE("", "", "stone", Blocks.IRON_ORE),
        DEEPSLATE("deepslate_", "Deepslate ", "deepslate", Blocks.DEEPSLATE_IRON_ORE),
    }

    /**
     * What one [form] of one [material] registered: its [blocks] and its [items]. An ore form has a block and an item per
     * [OreBase], in that order, other block forms have one of each, and an item form has one item and no block.
     */
    class Piece(
        val material: Material,
        val form: Form,
        val blocks: List<DeferredBlock<Block>>,
        val items: List<DeferredItem<out Item>>,
    ) {
        /** The only block of the form. */
        val block: DeferredBlock<Block> get() = blocks.single()

        /** The only item of the form. */
        val item: DeferredItem<out Item> get() = items.single()
    }

    private val pieces: Map<Material, Map<Form, Piece>> =
        Material.entries.filter { it.hasContent }.associateWith { material -> material.forms.associateWith { register(material, it) } }

    /** Every piece, material by material in the order of [Material.forms]. */
    val ALL: List<Piece> = pieces.values.flatMap { it.values }

    /** Every piece that is a block. */
    val BLOCK_PIECES: List<Piece> = ALL.filter { it.blocks.isNotEmpty() }

    /** Every piece that is an item and not a block. */
    val ITEM_PIECES: List<Piece> = ALL.filter { it.blocks.isEmpty() }

    /** The piece of [material]'s [form]; [material] must have content and list the form. */
    operator fun get(material: Material, form: Form): Piece =
        pieces[material]?.get(form) ?: error("${material.id} has no content for the ${form.name} form")

    fun register(bus: IEventBus) {
        BLOCKS.register(bus)
        ITEMS.register(bus)
    }

    private fun register(material: Material, form: Form): Piece {
        val name = material.textureName(form)
        return when {
            form.kind == Form.Kind.ITEM -> Piece(material, form, emptyList(), listOf(ITEMS.registerSimpleItem(name)))
            form == Form.ORE_OVERLAY -> OreBase.entries.map { base ->
                block("${base.namePrefix}${material.id}_ore", base.copying)
            }.let { blocks -> Piece(material, form, blocks.map { it.first }, blocks.map { it.second }) }
            else -> block(name, if (form == Form.RAW_BLOCK) Blocks.RAW_IRON_BLOCK else Blocks.IRON_BLOCK)
                .let { (block, item) -> Piece(material, form, listOf(block), listOf(item)) }
        }
    }

    /** A block and its item, made like [copying]. */
    private fun block(name: String, copying: Block): Pair<DeferredBlock<Block>, DeferredItem<out Item>> {
        val block = BLOCKS.registerSimpleBlock(name, Supplier { BlockBehaviour.Properties.ofFullCopy(copying) })
        return block to ITEMS.registerSimpleBlockItem(block)
    }
}
