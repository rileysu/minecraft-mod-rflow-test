package com.rileysu.rtech.art

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Pure layer: placeholder Texture templates follow the template pixel rules (ADR 0021). */
class PlaceholderTemplatesTest {

    @TempDir
    lateinit var folder: Path

    @Test
    fun `every template is 16 by 16`() {
        Template.entries.forEach { template ->
            val image = PlaceholderTemplates.image(template)
            assertEquals(16 to 16, image.width to image.height, "size of ${template.path}")
        }
    }

    @Test
    fun `every pixel is a template gray at full alpha or fully transparent`() {
        Template.entries.forEach { template ->
            PlaceholderTemplates.image(template).pixels().forEach { argb ->
                val alpha = argb ushr 24
                val rgb = argb and 0xFFFFFF
                assertTrue(
                    alpha == 0 || (alpha == 255 && rgb in TEMPLATE_GRAYS),
                    "${template.path} has pixel #${argb.toUInt().toString(16)}",
                )
            }
        }
    }

    @Test
    fun `templates that fill a whole face are fully opaque`() {
        FULL_FACE.forEach { template ->
            assertTrue(PlaceholderTemplates.image(template).pixels().all { it ushr 24 == 255 }, template.path)
        }
    }

    @Test
    fun `ore overlay and placeholder front let what is under them show through`() {
        listOf(Template.ORE_OVERLAY, Template.PLACEHOLDER_FRONT).forEach { template ->
            assertTrue(PlaceholderTemplates.image(template).pixels().any { it ushr 24 == 0 }, template.path)
        }
    }

    @Test
    fun `drawing into an empty folder writes every template as a PNG at its path`() {
        val report = PlaceholderTemplates.drawMissing(folder)

        assertEquals(Template.entries, report.drawn)
        assertEquals(emptyList(), report.kept)
        Template.entries.forEach { template ->
            val written = ImageIO.read(folder.resolve("${template.path}.png").toFile())
            assertContentEquals(PlaceholderTemplates.image(template).pixels(), written.pixels(), template.path)
        }
    }

    @Test
    fun `drawing keeps a template that already exists`() {
        val drawn = folder.resolve("fronts/placeholder.png")
        drawn.parent.createDirectories()
        drawn.writeBytes(HAND_DRAWN)

        val report = PlaceholderTemplates.drawMissing(folder)

        assertEquals(listOf(Template.PLACEHOLDER_FRONT), report.kept)
        assertEquals(Template.entries - Template.PLACEHOLDER_FRONT, report.drawn)
        assertContentEquals(HAND_DRAWN, drawn.readBytes())
        assertTrue(Files.exists(folder.resolve("ingot.png")))
    }

    private fun BufferedImage.pixels(): IntArray = getRGB(0, 0, width, height, null, 0, width)

    private companion object {
        val TEMPLATE_GRAYS = setOf(0x333333, 0x666666, 0x999999, 0xCCCCCC, 0xFFFFFF)
        val FULL_FACE = listOf(Template.STORAGE_BLOCK, Template.RAW_BLOCK, Template.CABLE, Template.CASING)
        val HAND_DRAWN = byteArrayOf(1, 2, 3)
    }
}
