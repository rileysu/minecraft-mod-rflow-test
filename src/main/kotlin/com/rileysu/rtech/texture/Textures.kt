package com.rileysu.rtech.texture

import com.rileysu.rtech.RTech
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Tier
import java.awt.image.BufferedImage
import java.nio.file.Path

/** Where a generated texture goes, eg `TexturePath(ITEM, "tin_ingot")`. */
data class TexturePath(val kind: Form.Kind, val name: String) {
    /** The path under a resources root, eg `assets/rtech/textures/item/tin_ingot.png`. */
    val resource: String get() = "assets/${RTech.MOD_ID}/textures/${kind.name.lowercase()}/$name.png"
}

/** Renders every RTech texture from the Texture templates (ADR 0021). */
object Textures {

    /**
     * Colours the templates in [templates] into each texture, keyed by where it goes: each
     * [Material]'s forms, and each [Tier]'s casing, cable and placeholder front. Throws a
     * [TemplateException] naming the file when a template is missing or breaks a template rule.
     */
    fun render(templates: Path): Map<TexturePath, BufferedImage> {
        val folder = TemplateFolder(templates)
        val forms = Material.entries.flatMap { material ->
            material.forms.map { form ->
                TexturePath(form.kind, material.textureName(form)) to folder[form.template].colour(material.palette)
            }
        }
        val tiers = Tier.entries.flatMap { tier ->
            val palette = tier.signature.palette
            val id = tier.signature.id
            listOf(
                TexturePath(Form.Kind.BLOCK, "${id}_casing") to folder[CASING].colour(palette),
                TexturePath(Form.Kind.BLOCK, "${id}_cable") to folder[CABLE].colour(palette),
                TexturePath(Form.Kind.BLOCK, "${id}_placeholder_front") to
                    (folder[CASING] under folder[PLACEHOLDER_FRONT]).colour(palette),
            )
        }
        return (forms + tiers).toMap()
    }

    private const val CASING = "casing"
    private const val CABLE = "cable"
    private const val PLACEHOLDER_FRONT = "fronts/placeholder"
}

/** The templates folder, reading each template once by its path without `.png`. */
private class TemplateFolder(private val root: Path) {
    private val read = mutableMapOf<String, TextureTemplate>()

    operator fun get(template: String): TextureTemplate =
        read.getOrPut(template) { TextureTemplate.read(root.resolve("$template.png")) }
}
