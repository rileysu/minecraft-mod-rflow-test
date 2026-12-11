package com.rileysu.rtech.texture

import com.rileysu.rtech.art.PlaceholderTemplates
import com.rileysu.rtech.machine.Machine
import com.rileysu.rtech.material.Form.Kind.BLOCK
import com.rileysu.rtech.material.Form.Kind.ITEM
import com.rileysu.rtech.material.Material
import com.rileysu.rtech.material.Tier
import java.awt.Transparency
import java.awt.color.ColorSpace
import java.awt.image.BufferedImage
import java.awt.image.ComponentColorModel
import java.awt.image.DataBuffer
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteExisting
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Pure layer: the texture render entry point colours Texture templates with Palettes (ADR 0021). */
class TexturesTest {

    @TempDir
    lateinit var templates: Path

    @BeforeTest
    fun `start from a complete templates folder`() {
        PlaceholderTemplates.drawMissing(templates)
    }

    @Test
    fun `renders every material, form and tier texture at its vanilla style path`() {
        val rendered = Textures.render(templates, machines = emptyList()).keys.map { it.resource }

        assertEquals(EXPECTED.values.flatten().map { "assets/rtech/textures/$it.png" }.sorted(), rendered.sorted())
    }

    @Test
    fun `every texture is 16 by 16 and uses only its Palette and full transparency`() {
        val rendered = Textures.render(templates, machines = emptyList()).mapKeys { (path, _) -> path.resource }

        EXPECTED.forEach { (material, paths) ->
            val allowed = with(material.palette) { listOf(darkest, dark, mid, light, lightest) }.opaque() + TRANSPARENT
            paths.forEach { path ->
                val image = rendered.getValue("assets/rtech/textures/$path.png")
                assertEquals(16 to 16, image.width to image.height, path)
                val used = image.getRGB(0, 0, 16, 16, null, 0, 16).toSet()
                assertTrue(allowed.containsAll(used), "$path uses ${used - allowed.toSet()}")
            }
        }
    }

    @Test
    fun `each template gray becomes its Palette shade and transparency stays transparent`() {
        write("ingot", rgb = intArrayOf(0x333333, 0x666666, 0x999999, 0xCCCCCC, 0xFFFFFF).opaque())

        val ingot = Textures.render(templates).getValue(TexturePath(ITEM, "tin_ingot"))

        val palette = Material.TIN.palette
        val expected = listOf(palette.darkest, palette.dark, palette.mid, palette.light, palette.lightest).opaque() +
            TRANSPARENT
        assertEquals(expected, (0..5).map { ingot.getRGB(it, 0) })
    }

    @Test
    fun `a template saved as a gray and alpha PNG reads its stored grays`() {
        val model = ComponentColorModel(
            ColorSpace.getInstance(ColorSpace.CS_GRAY), true, false, Transparency.TRANSLUCENT, DataBuffer.TYPE_BYTE,
        )
        val image = BufferedImage(model, model.createCompatibleWritableRaster(16, 16), false, null)
        image.raster.setPixel(0, 0, intArrayOf(0x33, 255))
        image.raster.setPixel(1, 0, intArrayOf(0xCC, 255))
        ImageIO.write(image, "png", templates.resolve("ingot.png").toFile())

        val ingot = Textures.render(templates).getValue(TexturePath(ITEM, "tin_ingot"))

        val palette = Material.TIN.palette
        assertEquals(listOf(palette.darkest, palette.light).opaque() + TRANSPARENT, (0..2).map { ingot.getRGB(it, 0) })
    }

    @Test
    fun `a gray outside the 5 template grays fails naming the file and the pixel`() {
        write("fronts/placeholder", rgb = listOf(OPAQUE or 0x333333, OPAQUE or 0x343434))

        val error = assertFailsWith<TemplateException> { Textures.render(templates) }

        assertContains(error.message!!, Path.of("fronts", "placeholder.png").toString())
        assertContains(error.message!!, "pixel (1, 0)")
        assertContains(error.message!!, "#343434")
    }

    @Test
    fun `an alpha other than 0 or 255 fails naming the file and the pixel`() {
        write("dust", rgb = listOf(TRANSPARENT, TRANSPARENT, (0x80 shl 24) or 0xFFFFFF))

        val error = assertFailsWith<TemplateException> { Textures.render(templates) }

        assertContains(error.message!!, "dust.png")
        assertContains(error.message!!, "pixel (2, 0)")
        assertContains(error.message!!, "alpha 128")
    }

    @Test
    fun `a template that is not 16 by 16 fails naming the file`() {
        ImageIO.write(BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", templates.resolve("cable.png").toFile())

        val error = assertFailsWith<TemplateException> { Textures.render(templates) }

        assertContains(error.message!!, "cable.png")
        assertContains(error.message!!, "32×16")
    }

    @Test
    fun `a missing template fails naming it`() {
        templates.resolve("nugget.png").deleteExisting()

        val error = assertFailsWith<TemplateException> { Textures.render(templates) }

        assertContains(error.message!!, "missing")
        assertContains(error.message!!, "nugget.png")
    }

    @Test
    fun `a drawn machine front lies over the casing once per tier in its range`() {
        drawFrontFixtures()

        val fronts = Textures.render(templates, listOf(Machine("crusher", Tier.ONE..Tier.TWO)))

        val expected = listOf(Material.BRONZE, Material.STEEL).map { (it.palette.lightest to it.palette.mid).opaque() }
        val actual = listOf("bronze", "steel").map { tier ->
            val front = fronts.getValue(TexturePath(BLOCK, "${tier}_crusher_front"))
            front.getRGB(0, 0) to front.getRGB(1, 1)
        }
        assertEquals(expected, actual)
        assertEquals(listOf("bronze_crusher_front", "steel_crusher_front"), fronts.keys.map { it.name }.filter { "crusher" in it })
    }

    @Test
    fun `a machine without a drawn front gets the placeholder front over the casing`() {
        drawFrontFixtures()

        val fronts = Textures.render(templates, listOf(Machine("smelter", Tier.THREE..Tier.THREE)))

        val front = fronts.getValue(TexturePath(BLOCK, "invar_smelter_front"))
        val palette = Material.INVAR.palette
        assertEquals((palette.mid to palette.darkest).opaque(), front.getRGB(0, 0) to front.getRGB(1, 1))
    }

    /**
     * A casing of `MID` gray, a crusher front with one `LIGHTEST` pixel at (0, 0) and a placeholder
     * front with one `DARKEST` pixel at (1, 1), so each front pixel shows which template drew it.
     */
    private fun drawFrontFixtures() {
        write("casing") { for (y in 0 until 16) for (x in 0 until 16) setRGB(x, y, OPAQUE or 0x999999) }
        write("fronts/crusher") { setRGB(0, 0, OPAQUE or 0xFFFFFF) }
        write("fronts/placeholder") { setRGB(1, 1, OPAQUE or 0x333333) }
    }

    /** Writes a template whose first row starts with [rgb] as ARGB values, and is transparent elsewhere. */
    private fun write(template: String, rgb: List<Int>) =
        write(template) { rgb.forEachIndexed { x, argb -> setRGB(x, 0, argb) } }

    /** Writes a 16×16 template that [draw] paints onto a transparent ARGB image. */
    private fun write(template: String, draw: BufferedImage.() -> Unit) {
        val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB).apply(draw)
        val file = templates.resolve("$template.png")
        file.parent.createDirectories()
        ImageIO.write(image, "png", file.toFile())
    }

    private fun IntArray.opaque(): List<Int> = toList().opaque()

    private fun List<Int>.opaque(): List<Int> = map { OPAQUE or it }

    private fun Pair<Int, Int>.opaque(): Pair<Int, Int> = (OPAQUE or first) to (OPAQUE or second)

    private companion object {
        const val OPAQUE = 0xFF shl 24
        const val TRANSPARENT = 0

        /** Every generated texture, by the material whose Palette colours it; Invar, Titanium and Endsteel are Palette only. */
        val EXPECTED: Map<Material, List<String>> = mapOf(
            Material.TIN to listOf(
                "block/tin_ore_overlay", "item/raw_tin", "block/raw_tin_block", "item/tin_dust",
                "item/tin_ingot", "item/tin_nugget", "block/tin_block",
            ),
            Material.BRONZE to listOf(
                "item/bronze_ingot", "item/bronze_nugget", "block/bronze_block",
                "block/bronze_casing", "block/bronze_placeholder_front", "block/bronze_cable",
            ),
            Material.STEEL to listOf(
                "item/steel_ingot", "item/steel_nugget", "block/steel_block",
                "block/steel_casing", "block/steel_placeholder_front", "block/steel_cable",
            ),
            Material.IRON to listOf("item/iron_dust"),
            Material.COPPER to listOf("item/copper_dust"),
            Material.GOLD to listOf("item/gold_dust"),
            Material.COKE to listOf("item/coke", "block/coke_block"),
            Material.INVAR to listOf("block/invar_casing", "block/invar_placeholder_front", "block/invar_cable"),
            Material.TITANIUM to listOf(
                "block/titanium_casing", "block/titanium_placeholder_front", "block/titanium_cable",
            ),
            Material.ENDSTEEL to listOf(
                "block/endsteel_casing", "block/endsteel_placeholder_front", "block/endsteel_cable",
            ),
        )
    }
}
