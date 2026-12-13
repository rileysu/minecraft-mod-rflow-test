package com.rileysu.rtech.material

import com.rileysu.rtech.material.Form.DUST
import com.rileysu.rtech.material.Form.INGOT
import com.rileysu.rtech.material.Form.NUGGET
import com.rileysu.rtech.material.Form.ORE_OVERLAY
import com.rileysu.rtech.material.Form.RAW
import com.rileysu.rtech.material.Form.RAW_BLOCK
import com.rileysu.rtech.material.Form.STORAGE_BLOCK

/**
 * The shape a [Material] takes as one item or block, with one Texture template at [template]
 * under `src/art/templates`. [textureName] follows vanilla, eg `tin_ingot` or `raw_tin_block`.
 * [tagPath] is the form's `c:` tag path (ADR 0008) and [displayName] its English name, for a material
 * named by an id such as `tin` or a name such as `Tin`.
 */
enum class Form(
    val template: String,
    val kind: Kind,
    private val pattern: String,
    private val tagPattern: String,
    private val namePattern: String,
) {
    ORE_OVERLAY("ore_overlay", Kind.BLOCK, "%s_ore_overlay", "ores/%s", "%s Ore"),
    RAW("raw", Kind.ITEM, "raw_%s", "raw_materials/%s", "Raw %s"),
    RAW_BLOCK("raw_block", Kind.BLOCK, "raw_%s_block", "storage_blocks/raw_%s", "Block of Raw %s"),
    DUST("dust", Kind.ITEM, "%s_dust", "dusts/%s", "%s Dust"),
    INGOT("ingot", Kind.ITEM, "%s_ingot", "ingots/%s", "%s Ingot"),
    NUGGET("nugget", Kind.ITEM, "%s_nugget", "nuggets/%s", "%s Nugget"),
    STORAGE_BLOCK("storage_block", Kind.BLOCK, "%s_block", "storage_blocks/%s", "Block of %s");

    fun textureName(material: String): String = pattern.format(material)

    /** The path of the `c:` tag the form's items or blocks carry, eg `ingots/tin`. */
    fun tagPath(material: String): String = tagPattern.format(material)

    /** The English name of the form, eg `Tin Ingot`. */
    fun displayName(material: String): String = namePattern.format(material)

    /** Whether a form is an item or a block. */
    enum class Kind { ITEM, BLOCK }
}

/**
 * A substance RTech makes [forms] of, with exactly one [palette]. [renamed] gives a form a name
 * other than its [Form.textureName], as Coke's raw form is `coke`. A material with [hasContent] false has its
 * Textures only, and its items and blocks are not registered until the tier that makes them.
 */
enum class Material(
    val palette: Palette,
    val forms: List<Form> = emptyList(),
    private val renamed: Map<Form, String> = emptyMap(),
    val hasContent: Boolean = true,
) {
    TIN(
        Palette(0x3E4A54, 0x63717C, 0x8C9BA6, 0xB7C4CC, 0xE2EBF0),
        listOf(ORE_OVERLAY, RAW, RAW_BLOCK, DUST, INGOT, NUGGET, STORAGE_BLOCK),
    ),
    BRONZE(Palette(0x4A2C12, 0x7A4A1E, 0xA8692C, 0xCF9150, 0xEDC48A), listOf(INGOT, NUGGET, STORAGE_BLOCK)),
    STEEL(Palette(0x2B2E33, 0x474C53, 0x6B7178, 0x959BA2, 0xC3C8CD), listOf(INGOT, NUGGET, STORAGE_BLOCK), hasContent = false),
    IRON(Palette(0x5A5550, 0x85807A, 0xADA8A2, 0xD2CEC9, 0xF0EEEB), listOf(DUST)),
    COPPER(Palette(0x5C2A16, 0x8F4425, 0xC26A3E, 0xE0905F, 0xF6BC92), listOf(DUST)),
    GOLD(Palette(0x7A4A00, 0xB07A0A, 0xDDAA1E, 0xF5D24A, 0xFFF08C), listOf(DUST)),
    COKE(
        Palette(0x141517, 0x24262A, 0x383B40, 0x50545A, 0x6E737A),
        listOf(RAW, RAW_BLOCK),
        renamed = mapOf(RAW to "coke", RAW_BLOCK to "coke_block"),
        hasContent = false,
    ),
    INVAR(Palette(0x3F4A40, 0x627063, 0x8A9A8B, 0xB3C2B3, 0xDCE6DC)),
    TITANIUM(Palette(0x3A3848, 0x5C5970, 0x847F99, 0xAEA9C2, 0xD9D5E8)),
    ENDSTEEL(Palette(0x0F1F24, 0x1C3B40, 0x2E6363, 0x4E9690, 0x86CFC1));

    /** The material's id, eg `tin`. */
    val id: String = name.lowercase()

    /** The material's name, eg `Tin`. */
    val displayName: String = id.replaceFirstChar(Char::uppercase)

    fun textureName(form: Form): String = renamed[form] ?: form.textureName(id)
}
