package com.rileysu.rtech.texture

import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.walk
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Pure layer: the committed textures under `src/generated/resources` match a fresh render of the
 * real templates, so a Palette or template change without `runData` fails `check` (ADR 0005).
 */
class CommittedTexturesTest {

    private val templates = folder("rtech.templates")
    private val generated = folder("rtech.generated")

    @Test
    fun `the committed textures are exactly the rendered textures, pixel for pixel`() {
        val rendered = Textures.render(templates).mapKeys { (path, _) -> path.resource }

        val committed = generated.resolve("assets/rtech/textures").walk()
            .filter { it.extension == "png" }
            .map { generated.relativize(it).invariantSeparatorsPathString }
        assertEquals(rendered.keys.sorted(), committed.sorted().toList(), "run ./gradlew runData")
        rendered.forEach { (path, image) ->
            val file = ImageIO.read(generated.resolve(path).toFile())
            assertContentEquals(image.pixels(), file.pixels(), "$path differs from its render; run ./gradlew runData")
        }
    }

    private fun BufferedImage.pixels(): IntArray = getRGB(0, 0, width, height, null, 0, width)

    /** A folder the Gradle test task passes in as a system property. */
    private fun folder(property: String): Path =
        Path(requireNotNull(System.getProperty(property)) { "the Gradle test task sets $property" })
}
