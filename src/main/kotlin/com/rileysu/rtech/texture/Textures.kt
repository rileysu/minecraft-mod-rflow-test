package com.rileysu.rtech.texture

import com.rileysu.rtech.RTech
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.material.Form
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Tier
import java.awt.image.BufferedImage
import java.nio.file.Path
import kotlin.io.path.exists

/** Where a generated texture goes, eg `TexturePath(ITEM, "tin_ingot")`. */
data class TexturePath(val kind: Form.Kind, val name: String) {
    /** The path under a resources root, eg `assets/rtech/textures/item/tin_ingot.png`. */
    val resource: String get() = "assets/${RTech.MOD_ID}/textures/${kind.name.lowercase()}/$name.png"
}

/** Renders every RTech texture from the Texture templates (ADR 0021). */
object Textures {

    /**
     * Colours the templates in [templates] into each texture, keyed by where it goes: each
     * [Material]'s forms, each [Tier]'s casing, cable and placeholder front, and each of
     * [machines]' fronts. Throws a [TemplateException] naming the file when a template is missing
     * or breaks a template rule.
     */
    fun render(templates: Path, machines: List<Machine> = Machine.ALL + Machine.BATTERY): Map<TexturePath, BufferedImage> {
        val folder = TemplateFolder(templates)
        val forms = Material.entries.flatMap { material ->
            material.forms.map { form ->
                RenderedTexture(TexturePath(form.kind, material.textureName(form)), folder[form.template].colour(material.palette))
            }
        }
        val tiers = Tier.entries.flatMap { tier ->
            listOf(
                RenderedTexture(TexturePath(Form.Kind.BLOCK, "${tier.id}_casing"), folder[CASING].colour(tier.palette)),
                RenderedTexture(TexturePath(Form.Kind.BLOCK, "${tier.id}_cable"), folder[CABLE].colour(tier.palette)),
                folder.front(PLACEHOLDER, tier),
            )
        }
        val fronts = machines.flatMap { machine ->
            Tier.entries.filter { it in machine.tiers }.map { folder.front(machine.id, it) }
        }
        return (forms + tiers + fronts).associateBy(RenderedTexture::path, RenderedTexture::image)
    }

    /**
     * The machine front rule: `fronts/<machine>` when drawn, else `fronts/placeholder`, laid over
     * [tier]'s casing and coloured with its signature Palette.
     */
    private fun TemplateFolder.front(machine: String, tier: Tier): RenderedTexture {
        val front = "$FRONTS/$machine".takeIf { has(it) } ?: "$FRONTS/$PLACEHOLDER"
        return RenderedTexture(
            TexturePath(Form.Kind.BLOCK, "${tier.id}_${machine}_front"),
            (this[CASING] under this[front]).colour(tier.palette),
        )
    }

    private val Tier.id get() = signature.id
    private val Tier.palette get() = signature.palette

    private const val CASING = "casing"
    private const val CABLE = "cable"
    private const val FRONTS = "fronts"
    private const val PLACEHOLDER = "placeholder"
}

/** One coloured texture and where it goes. */
private data class RenderedTexture(val path: TexturePath, val image: BufferedImage)

/** The templates folder, reading each template once by its path without `.png`. */
private class TemplateFolder(private val root: Path) {
    private val read = mutableMapOf<String, TextureTemplate>()

    fun has(template: String): Boolean = file(template).exists()

    operator fun get(template: String): TextureTemplate = read.getOrPut(template) { TextureTemplate.read(file(template)) }

    private fun file(template: String): Path = root.resolve("$template.png")
}
