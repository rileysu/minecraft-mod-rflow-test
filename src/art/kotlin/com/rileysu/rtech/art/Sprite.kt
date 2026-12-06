package com.rileysu.rtech.art

import java.awt.image.BufferedImage

/** The 5 Texture template grays, darkest to lightest; each maps to one Palette shade (ADR 0021). */
enum class Shade(val rgb: Int) {
    DARKEST(0x333333),
    DARK(0x666666),
    MID(0x999999),
    LIGHT(0xCCCCCC),
    LIGHTEST(0xFFFFFF);

    /** The shade at the other end of the ramp, so `DARKEST` becomes `LIGHTEST` and `MID` stays. */
    fun inverted(): Shade = entries[entries.lastIndex - ordinal]
}

/** One pixel of a [Sprite], from the top left. */
data class Pixel(val x: Int, val y: Int)

/** A set of pixels; shapes combine with [or], [and] and [minus]. */
fun interface Mask {
    operator fun contains(pixel: Pixel): Boolean

    infix fun or(other: Mask): Mask = Mask { it in this || it in other }

    infix fun and(other: Mask): Mask = Mask { it in this && it in other }

    infix fun minus(other: Mask): Mask = Mask { it in this && it !in other }

    companion object {
        fun rect(x: Int, y: Int, width: Int, height: Int): Mask =
            Mask { (px, py) -> px in x until x + width && py in y until y + height }

        /** A [rect] without its 4 corner pixels. */
        fun roundedRect(x: Int, y: Int, width: Int, height: Int): Mask =
            rect(x, y, width, height) minus
                (rect(x, y, 1, 1) or rect(x + width - 1, y, 1, 1) or
                    rect(x, y + height - 1, 1, 1) or rect(x + width - 1, y + height - 1, 1, 1))

        /** The ellipse inscribed in the rect, tested at each pixel's centre. */
        fun ellipse(x: Int, y: Int, width: Int, height: Int): Mask {
            val radiusX = width / 2.0
            val radiusY = height / 2.0
            return Mask { (px, py) ->
                val dx = (px + 0.5 - (x + radiusX)) / radiusX
                val dy = (py + 0.5 - (y + radiusY)) / radiusY
                dx * dx + dy * dy <= 1.0
            }
        }
    }
}

/** Whether a painted shape stands out of the surface or sits in it, which flips its light and shadow. */
enum class Relief { RAISED, SUNKEN }

/**
 * A 16×16 Texture template under construction. Every pixel is a [Shade] or transparent, so a
 * sprite cannot hold a value the template rules reject.
 */
class Sprite {
    private val pixels = arrayOfNulls<Shade>(SIZE * SIZE)

    /**
     * Paints [mask] lit from the top left with a 2 pixel bevel: the top and left edges get
     * `LIGHTEST` then `LIGHT`, the bottom and right edges `DARKEST` then `DARK`, and the rest `MID`.
     * [Relief.SUNKEN] inverts each shade.
     */
    fun paint(mask: Mask, relief: Relief = Relief.RAISED): Sprite {
        val inside = Mask { it.x in 0 until SIZE && it.y in 0 until SIZE && it in mask }
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            if (Pixel(x, y) !in inside) continue
            val raised = bevel(inside, x, y)
            pixels[y * SIZE + x] = if (relief == Relief.RAISED) raised else raised.inverted()
        }
        return this
    }

    fun toImage(): BufferedImage {
        val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            image.setRGB(x, y, pixels[y * SIZE + x]?.let { OPAQUE or it.rgb } ?: TRANSPARENT)
        }
        return image
    }

    private fun bevel(inside: Mask, x: Int, y: Int): Shade {
        fun litAt(depth: Int) = Pixel(x, y - depth) !in inside || Pixel(x - depth, y) !in inside
        fun shadowAt(depth: Int) = Pixel(x, y + depth) !in inside || Pixel(x + depth, y) !in inside
        return when {
            litAt(1) -> Shade.LIGHTEST
            shadowAt(1) -> Shade.DARKEST
            litAt(2) -> Shade.LIGHT
            shadowAt(2) -> Shade.DARK
            else -> Shade.MID
        }
    }

    companion object {
        const val SIZE = 16
        private const val OPAQUE = 0xFF shl 24
        private const val TRANSPARENT = 0
    }
}
