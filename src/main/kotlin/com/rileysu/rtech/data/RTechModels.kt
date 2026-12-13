package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.RTechComponents
import com.rileysu.rtech.RTechContent
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.rileysu.rtech.RegisteredCable
import com.rileysu.rtech.RegisteredMachine
import com.rileysu.rtech.energy.CableBlock
import com.rileysu.rtech.energy.CableConnection
import com.rileysu.rtech.machine.MachineBlock
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material as RTechMaterial
import com.rileysu.rtech.material.Tier
import java.util.stream.Stream
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.ModelProvider
import net.minecraft.client.data.models.blockstates.ConditionBuilder
import net.minecraft.client.data.models.blockstates.MultiPartGenerator
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator
import net.minecraft.client.data.models.blockstates.PropertyDispatch
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.data.models.model.ModelLocationUtils
import net.minecraft.client.data.models.model.ModelInstance
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.data.models.model.TextureSlot
import net.minecraft.client.renderer.block.dispatch.VariantMutator
import net.minecraft.client.renderer.item.properties.select.ComponentContents
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.core.Direction
import net.minecraft.core.Holder
import net.minecraft.data.PackOutput
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block
import net.neoforged.neoforge.registries.DeferredItem

/**
 * Machine models: the tier's casing texture on 5 faces and the tier's front texture on the `facing` side, which
 * is the placeholder front until that machine's front is drawn (ADR 0021). A machine item shows the model of the
 * tier in its `rtech:tier` component.
 */
class RTechModels(output: PackOutput) : ModelProvider(output, RTech.MOD_ID) {

    override fun registerModels(blockModels: BlockModelGenerators, itemModels: ItemModelGenerators) {
        RTechContent.MACHINES.forEach { registerMachine(it, blockModels) }
        RTechContent.CABLES.forEach { registerCable(it, blockModels) }
        registerPlainBlocks(blockModels)
        (listOf(RTechContent.RAW_TIN, RTechContent.TIN_INGOT, RTechContent.TIN_NUGGET, RTechContent.BRONZE_INGOT, RTechContent.BRONZE_NUGGET) + RTechContent.DUSTS)
            .forEach { itemModels.generateFlatItem(it.get(), ModelTemplates.FLAT_ITEM) }
        // The Upgrade Kit and the Wrench borrow a casing texture until its own is drawn.
        listOf(
            FlatItem(RTechContent.BRONZE_CASING, "bronze_casing"),
            FlatItem(RTechContent.STEEL_CASING, "steel_casing"),
            FlatItem(RTechContent.STEEL_UPGRADE_KIT, "steel_casing"),
            FlatItem(RTechContent.WRENCH, "bronze_casing"),
        ).forEach { (item, texture) ->
            val model = ModelTemplates.FLAT_ITEM.create(item.get(), TextureMapping.layer0(blockTexture(texture)), blockModels.modelOutput)
            blockModels.registerSimpleItemModel(item.get(), model)
        }
    }

    /**
     * A tin ore is the vanilla stone or deepslate cube with the ore overlay laid over it, and the other plain blocks
     * are cubes of their own texture.
     */
    private fun registerPlainBlocks(blockModels: BlockModelGenerators) {
        val bases = mapOf(RTechContent.TIN_ORE to "stone", RTechContent.DEEPSLATE_TIN_ORE to "deepslate")
        bases.forEach { (ore, base) ->
            val id = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${ore.id.path}")
            val overlay = "${RTech.MOD_ID}:block/${RTechMaterial.TIN.textureName(Form.ORE_OVERLAY)}"
            blockModels.modelOutput.accept(id, ModelInstance { oreModel("minecraft:block/$base", overlay) })
            blockModels.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ore.get(), BlockModelGenerators.plainVariant(id)))
            blockModels.registerSimpleItemModel(ore.get(), id)
        }
        RTechContent.PLAIN_BLOCKS.filterNot { it in bases }.forEach {
            blockModels.createTrivialCube(it.get())
            blockModels.registerSimpleItemModel(it.get(), ModelLocationUtils.getModelLocation(it.get()))
        }
    }

    /** A cube of [base] with a second cube of [overlay] on its faces. */
    private fun oreModel(base: String, overlay: String): JsonObject {
        fun cube(texture: String, from: Float, to: Float) = JsonObject().apply {
            add("from", JsonArray().apply { repeat(3) { add(from) } })
            add("to", JsonArray().apply { repeat(3) { add(to) } })
            add("faces", JsonObject().apply {
                Direction.entries.forEach { add(it.serializedName, JsonObject().apply { addProperty("texture", texture) }) }
            })
        }
        return JsonObject().apply {
            add("textures", JsonObject().apply { addProperty("base", base); addProperty("overlay", overlay); addProperty("particle", base) })
            add("elements", JsonArray().apply { add(cube("#base", 0f, 16f)); add(cube("#overlay", -OVERLAY_INSET, 16f + OVERLAY_INSET)) })
        }
    }

    private fun registerMachine(registered: RegisteredMachine<*>, blockModels: BlockModelGenerators) {
        val machine = registered.machine
        val modelOf: Map<Tier, Identifier> = Tier.entries.filter { it in machine.tiers }.associateWith { tier ->
            val casing = blockTexture("${tier.signature.id}_casing")
            val front = blockTexture("${tier.signature.id}_${machine.id}_front")
            ModelTemplates.CUBE_ORIENTABLE.create(
                Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${tier.signature.id}_${machine.id}"),
                TextureMapping().put(TextureSlot.TOP, casing).put(TextureSlot.SIDE, casing).put(TextureSlot.FRONT, front),
                blockModels.modelOutput,
            )
        }
        // Tiers outside the machine's range are never placed, so they borrow the nearest model to keep the blockstate total.
        fun modelAt(number: Int): Identifier = modelOf.getValue(Tier.of(number).coerceIn(machine.tiers.start, machine.tiers.endInclusive))

        blockModels.blockStateOutput.accept(
            MultiVariantGenerator.dispatch(registered.block.get())
                .with(PropertyDispatch.initial(MachineBlock.TIER).generate { BlockModelGenerators.plainVariant(modelAt(it)) })
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING),
        )
        blockModels.itemModelOutput.accept(
            registered.item.get(),
            ItemModelUtils.select(
                ComponentContents(RTechComponents.TIER.get()),
                ItemModelUtils.plainModel(modelOf.getValue(machine.tiers.start)),
                modelOf.map { (tier, model) -> ItemModelUtils.`when`(tier, ItemModelUtils.plainModel(model)) },
            ),
        )
    }

    /**
     * A cable is a multipart model, a centre cube plus an arm for each face that joins a cable or an endpoint, in
     * the tier's cable texture. The arm model points north and is turned to each face.
     */
    private fun registerCable(registered: RegisteredCable, blockModels: BlockModelGenerators) {
        val material = registered.tier.signature.id
        val texture = "${RTech.MOD_ID}:block/${material}_cable"
        val centre = cableModel("${material}_cable_centre", texture, CENTRE_FROM, CENTRE_TO, blockModels)
        val arm = cableModel("${material}_cable_arm", texture, ARM_FROM, ARM_TO, blockModels)
        val generator = MultiPartGenerator.multiPart(registered.block.get()).with(BlockModelGenerators.plainVariant(centre))
        CABLE_ARM_TURNS.forEach { (face, turn) ->
            val joined = ConditionBuilder().term(CableBlock.CONNECTIONS.getValue(face), CableConnection.CABLE, CableConnection.ENDPOINT)
            generator.with(joined, BlockModelGenerators.plainVariant(arm).with(turn))
        }
        blockModels.blockStateOutput.accept(generator)

        val inventory = ModelTemplates.CUBE_ALL.create(
            Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/${material}_cable_inventory"),
            TextureMapping.cube(blockTexture("${material}_cable")),
            blockModels.modelOutput,
        )
        blockModels.registerSimpleItemModel(registered.item.get(), inventory)
    }

    /** Writes a cuboid model textured all over with [texture] and returns its id. */
    private fun cableModel(
        name: String,
        texture: String,
        from: List<Int>,
        to: List<Int>,
        blockModels: BlockModelGenerators,
    ): Identifier {
        val id = Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/$name")
        val faces = JsonObject().apply {
            Direction.entries.forEach { add(it.serializedName, JsonObject().apply { addProperty("texture", "#cable") }) }
        }
        val element = JsonObject().apply {
            add("from", JsonArray().apply { from.forEach(::add) })
            add("to", JsonArray().apply { to.forEach(::add) })
            add("faces", faces)
        }
        val model = JsonObject().apply {
            add("textures", JsonObject().apply { addProperty("cable", texture); addProperty("particle", texture) })
            add("elements", JsonArray().apply { add(element) })
        }
        blockModels.modelOutput.accept(id, ModelInstance { model })
        return id
    }

    private fun blockTexture(name: String) = Material(Identifier.fromNamespaceAndPath(RTech.MOD_ID, "block/$name"))

    override fun getKnownBlocks(): Stream<out Holder<Block>> =
        Stream.of(
            RTechContent.MACHINES.stream().map { it.block },
            RTechContent.CABLES.stream().map { it.block },
            RTechContent.PLAIN_BLOCKS.stream(),
        ).flatMap { it }

    override fun getKnownItems(): Stream<out Holder<Item>> =
        Stream.concat(
            Stream.concat(RTechContent.MACHINES.stream().map { it.item }, RTechContent.CABLES.stream().map { it.item }),
            Stream.concat(
                Stream.of(RTechContent.BRONZE_CASING, RTechContent.STEEL_CASING, RTechContent.STEEL_UPGRADE_KIT, RTechContent.WRENCH),
                (listOf(RTechContent.RAW_TIN, RTechContent.TIN_INGOT, RTechContent.TIN_NUGGET, RTechContent.BRONZE_INGOT, RTechContent.BRONZE_NUGGET) + RTechContent.DUSTS).stream(),
            ),
        )

    private companion object {
        /** How far the ore overlay sits outside its base, so the two never share a plane. */
        const val OVERLAY_INSET = 0.01f

        /** Pixel corners of the centre cube and of the north arm, which reaches the block's north edge. */
        val CENTRE_FROM = listOf(6, 6, 6)
        val CENTRE_TO = listOf(10, 10, 10)
        val ARM_FROM = listOf(6, 6, 0)
        val ARM_TO = listOf(10, 10, 6)

        /** How the north arm turns to reach each face. */
        val CABLE_ARM_TURNS: Map<Direction, VariantMutator> = mapOf(
            Direction.NORTH to VariantMutator { it },
            Direction.EAST to BlockModelGenerators.Y_ROT_90,
            Direction.SOUTH to BlockModelGenerators.Y_ROT_180,
            Direction.WEST to BlockModelGenerators.Y_ROT_270,
            Direction.UP to BlockModelGenerators.X_ROT_270,
            Direction.DOWN to BlockModelGenerators.X_ROT_90,
        )
    }
}

/** An item drawn as a flat sprite of the block texture named [texture]. */
private data class FlatItem(val item: DeferredItem<*>, val texture: String)
