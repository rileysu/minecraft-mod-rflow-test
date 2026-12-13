package com.rileysu.rtech.data

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.MaterialContent
import net.minecraft.core.HolderSet
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.data.worldgen.BootstrapContext
import net.minecraft.data.worldgen.placement.PlacementUtils
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.BiomeTags
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.levelgen.GenerationStep
import net.minecraft.world.level.levelgen.VerticalAnchor
import net.minecraft.world.level.levelgen.feature.BlockReplacement
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.OreFeature
import net.minecraft.world.level.levelgen.placement.BiomeFilter
import net.minecraft.world.level.levelgen.placement.CountPlacement
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement
import net.minecraft.world.level.levelgen.placement.InSquarePlacement
import net.minecraft.world.level.levelgen.placement.PlacedFeature
import net.minecraft.world.level.levelgen.structure.templatesystem.HeightMatchTest
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest
import net.neoforged.neoforge.common.world.BiomeModifier
import net.neoforged.neoforge.common.world.BiomeModifiers
import net.neoforged.neoforge.registries.NeoForgeRegistries

/**
 * RTech's ore worldgen (ADR 0019): each ore is a [Feature] under `worldgen/feature/`, a placed feature that sets its
 * count and height, and a NeoForge biome modifier that adds it to the biomes it generates in.
 */
object RTechWorldgen {
    /** Tin's feature, placed feature and biome modifier are all named `rtech:tin_ore`. */
    private const val TIN = "tin_ore"
    private const val TIN_VEIN_SIZE = 10
    private const val TIN_VEINS_PER_CHUNK = 8
    private const val TIN_LOWEST_Y = -16
    private const val TIN_HIGHEST_Y = 112

    private fun <T : Any> key(registry: ResourceKey<out Registry<T>>, name: String): ResourceKey<T> =
        ResourceKey.create(registry, Identifier.fromNamespaceAndPath(RTech.MOD_ID, name))

    val TIN_FEATURE: ResourceKey<Feature> = key(Registries.FEATURE, TIN)
    val TIN_PLACED: ResourceKey<PlacedFeature> = key(Registries.PLACED_FEATURE, TIN)
    val TIN_MODIFIER: ResourceKey<BiomeModifier> = key(NeoForgeRegistries.Keys.BIOME_MODIFIERS, TIN)

    fun features(context: BootstrapContext<Feature>) {
        // The same replaceable rules vanilla's copper and iron use, so tin fills stone, tuff and deepslate alike.
        val stone: RuleTest = RuleTest.either(
            TagMatchTest(BlockTags.HEIGHT_SPECIFIC_ORE_REPLACEABLES), HeightMatchTest.min(0), TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES),
        )
        val deepslate: RuleTest = RuleTest.either(
            TagMatchTest(BlockTags.HEIGHT_SPECIFIC_ORE_REPLACEABLES), HeightMatchTest.max(8), TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES),
        )
        context.register(
            TIN_FEATURE,
            OreFeature(
                listOf(
                    BlockReplacement.replace(stone, MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[0].get().defaultBlockState()),
                    BlockReplacement.replace(deepslate, MaterialContent[Material.TIN, Form.ORE_OVERLAY].blocks[1].get().defaultBlockState()),
                ),
                TIN_VEIN_SIZE,
            ),
        )
    }

    fun placedFeatures(context: BootstrapContext<PlacedFeature>) {
        PlacementUtils.register(
            context,
            TIN_PLACED,
            context.lookup(Registries.FEATURE).getOrThrow(TIN_FEATURE),
            CountPlacement.of(TIN_VEINS_PER_CHUNK),
            InSquarePlacement.spread(),
            HeightRangePlacement.triangle(VerticalAnchor.absolute(TIN_LOWEST_Y), VerticalAnchor.absolute(TIN_HIGHEST_Y)),
            BiomeFilter.biome(),
        )
    }

    fun biomeModifiers(context: BootstrapContext<BiomeModifier>) {
        context.register(
            TIN_MODIFIER,
            BiomeModifiers.AddFeaturesBiomeModifier(
                context.lookup(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD),
                HolderSet.direct(context.lookup(Registries.PLACED_FEATURE).getOrThrow(TIN_PLACED)),
                GenerationStep.Decoration.UNDERGROUND_ORES,
            ),
        )
    }
}
