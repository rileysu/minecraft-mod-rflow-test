package com.rileysu.rtech.art

import com.rileysu.rtech.art.Mask.Companion.ellipse
import com.rileysu.rtech.art.Mask.Companion.rect
import com.rileysu.rtech.art.Mask.Companion.roundedRect
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

/** Each Texture template, by its path under `src/art/templates` without `.png`. */
enum class Template(val path: String) {
    INGOT("ingot"),
    NUGGET("nugget"),
    DUST("dust"),
    STORAGE_BLOCK("storage_block"),
    RAW("raw"),
    RAW_BLOCK("raw_block"),
    ORE_OVERLAY("ore_overlay"),
    CABLE("cable"),
    CASING("casing"),
    PLACEHOLDER_FRONT("fronts/placeholder"),
}

/** Which templates [PlaceholderTemplates.drawMissing] wrote, and which it left as they were. */
data class DrawReport(val drawn: List<Template>, val kept: List<Template>)

/**
 * Placeholder Texture templates built from plain geometric shapes, which stand in until the
 * maintainer draws each template by hand (ADR 0021).
 */
object PlaceholderTemplates {

    fun image(template: Template): BufferedImage = sprite(template).toImage()

    /** Writes a placeholder PNG for each template missing from [folder] and keeps every existing one. */
    fun drawMissing(folder: Path): DrawReport {
        val (kept, drawn) = Template.entries.partition { folder.pngFor(it).exists() }
        drawn.forEach { template ->
            val file = folder.pngFor(template)
            file.parent.createDirectories()
            check(ImageIO.write(image(template), "png", file.toFile())) { "no PNG writer for $file" }
        }
        return DrawReport(drawn = drawn, kept = kept)
    }

    private fun Path.pngFor(template: Template): Path = resolve("${template.path}.png")

    private fun sprite(template: Template): Sprite = when (template) {
        Template.INGOT -> Sprite()
            .paint(roundedRect(1, 5, 14, 7))
            .paint(rect(3, 6, 10, 3))

        Template.NUGGET -> Sprite()
            .paint(ellipse(3, 5, 7, 6))
            .paint(ellipse(7, 8, 6, 5))

        Template.DUST -> Sprite()
            .paint(ellipse(1, 6, 14, 16) and rect(0, 0, SIZE, 14))
            .paint(rect(5, 9, 1, 1) or rect(9, 8, 1, 1) or rect(7, 11, 1, 1) or rect(11, 11, 1, 1))

        Template.STORAGE_BLOCK -> Sprite()
            .paint(FULL_FACE)
            .paint(rect(2, 2, 12, 12))

        Template.RAW -> Sprite()
            .paint(ellipse(2, 3, 9, 8) or ellipse(6, 6, 8, 7) or ellipse(3, 8, 7, 6))

        Template.RAW_BLOCK -> Sprite()
            .paint(FULL_FACE)
            .paint(ellipse(1, 1, 7, 6))
            .paint(ellipse(8, 2, 7, 6))
            .paint(ellipse(2, 8, 6, 7))
            .paint(ellipse(9, 9, 6, 6))

        Template.ORE_OVERLAY -> Sprite()
            .paint(ellipse(2, 2, 4, 3))
            .paint(ellipse(9, 3, 4, 4))
            .paint(ellipse(5, 8, 3, 3))
            .paint(ellipse(10, 10, 4, 3))
            .paint(ellipse(2, 12, 3, 2))

        Template.CABLE -> (0 until SIZE step 4).fold(Sprite()) { sprite, y -> sprite.paint(rect(0, y, SIZE, 4)) }

        Template.CASING -> Sprite()
            .paint(FULL_FACE)
            .paint(rect(3, 3, 10, 10), Relief.SUNKEN)
            .paint(RIVETS)

        Template.PLACEHOLDER_FRONT -> (5..11 step 2).fold(Sprite().paint(rect(3, 3, 10, 10))) { sprite, y ->
            sprite.paint(rect(5, y, 6, 1), Relief.SUNKEN)
        }
    }

    private const val SIZE = Sprite.SIZE
    private val FULL_FACE = rect(0, 0, SIZE, SIZE)
    private val RIVETS = rect(1, 1, 1, 1) or rect(14, 1, 1, 1) or rect(1, 14, 1, 1) or rect(14, 14, 1, 1)
}
