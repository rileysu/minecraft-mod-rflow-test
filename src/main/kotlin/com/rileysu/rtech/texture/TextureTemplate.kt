package com.rileysu.rtech.texture

import com.rileysu.rtech.material.Palette
import com.rileysu.rtech.material.Shade
import java.awt.color.ColorSpace
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.exists

/** A Texture template breaks a template rule, or is missing; the message names the file. */
class TemplateException(message: String) : Exception(message)

/** A parsed 16×16 Texture template: each pixel is a [Shade] or transparent (`null`). */
class TextureTemplate private constructor(private val pixels: List<Shade?>) {

    /** This template with [top]'s opaque pixels laid over it, as a machine front lies over its casing. */
    infix fun under(top: TextureTemplate): TextureTemplate =
        TextureTemplate(pixels.zip(top.pixels) { below, above -> above ?: below })

    /** The template coloured with [palette], as an ARGB image. */
    fun colour(palette: Palette): BufferedImage {
        val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        pixels.forEachIndexed { index, shade ->
            image.setRGB(index % SIZE, index / SIZE, shade?.let { OPAQUE or palette[it] } ?: TRANSPARENT)
        }
        return image
    }

    companion object {
        const val SIZE = 16
        private const val OPAQUE = 0xFF shl 24
        private const val TRANSPARENT = 0
        private val GRAYS = mapOf(
            0x333333 to Shade.DARKEST,
            0x666666 to Shade.DARK,
            0x999999 to Shade.MID,
            0xCCCCCC to Shade.LIGHT,
            0xFFFFFF to Shade.LIGHTEST,
        )
        private val GRAY_NAMES = GRAYS.keys.joinToString { it.hex() }

        /**
         * Reads the template PNG at [file]. Each pixel must have alpha 0, or alpha 255 and one of
         * the 5 template grays; any other value, a size other than 16×16 or a missing file throws
         * a [TemplateException].
         */
        fun read(file: Path): TextureTemplate {
            if (!file.exists()) throw TemplateException("missing Texture template $file")
            val image = ImageIO.read(file.toFile()) ?: throw TemplateException("$file is not a PNG")
            if (image.width != SIZE || image.height != SIZE) {
                throw TemplateException("$file is ${image.width}×${image.height}; templates are ${SIZE}×$SIZE")
            }
            val pixels = (0 until SIZE * SIZE).map { index ->
                val (x, y) = index % SIZE to index / SIZE
                val argb = image.storedArgb(x, y)
                when (val alpha = argb ushr 24) {
                    0 -> null
                    255 -> GRAYS[argb and 0xFFFFFF] ?: throw TemplateException(
                        "$file pixel ($x, $y) has gray ${(argb and 0xFFFFFF).hex()}; templates use $GRAY_NAMES",
                    )
                    else -> throw TemplateException("$file pixel ($x, $y) has alpha $alpha; templates use alpha 0 or 255")
                }
            }
            return TextureTemplate(pixels)
        }

        /**
         * The pixel's ARGB as stored in the file. [BufferedImage.getRGB] converts gray PNGs from
         * linear gray to sRGB, so `#333333` would read as `#7C7C7C`; gray samples are read raw instead.
         */
        private fun BufferedImage.storedArgb(x: Int, y: Int): Int {
            if (colorModel.colorSpace.type != ColorSpace.TYPE_GRAY) return getRGB(x, y)
            fun sample(band: Int): Int = raster.getSample(x, y, band) * 255 / ((1 shl colorModel.getComponentSize(band)) - 1)
            val gray = sample(0)
            val alpha = if (colorModel.hasAlpha()) sample(1) else 255
            return (alpha shl 24) or (gray shl 16) or (gray shl 8) or gray
        }

        private fun Int.hex(): String = "#%06X".format(this)
    }
}
