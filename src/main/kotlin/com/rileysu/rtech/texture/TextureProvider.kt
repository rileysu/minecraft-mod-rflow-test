package com.rileysu.rtech.texture

import com.google.common.hash.Hashing
import com.rileysu.rtech.RTech
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import javax.imageio.ImageIO
import kotlin.io.path.Path
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.util.Util
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.data.event.GatherDataEvent

/** Writes each PNG that [Textures.render] makes from [templates]; it adds nothing of its own. */
class TextureProvider(private val output: PackOutput, private val templates: Path) : DataProvider {

    override fun run(cache: CachedOutput): CompletableFuture<*> = CompletableFuture.runAsync(
        {
            Textures.render(templates).forEach { (path, image) ->
                val png = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
                cache.writeIfNeeded(output.outputFolder.resolve(path.resource), png, hash(png))
            }
        },
        Util.backgroundExecutor().forName("rtechTextures"),
    )

    override fun getName(): String = "RTech textures"

    /** The SHA-1 that vanilla providers hand to [CachedOutput]; Guava deprecates it only for security use. */
    @Suppress("DEPRECATION")
    private fun hash(bytes: ByteArray) = Hashing.sha1().hashBytes(bytes)

    /** Registers [TextureProvider] in the `data` run, which passes the templates folder as `rtech.templates`. */
    @EventBusSubscriber(modid = RTech.MOD_ID, value = [Dist.CLIENT])
    companion object {
        private const val TEMPLATES_PROPERTY = "rtech.templates"

        @JvmStatic
        @SubscribeEvent
        fun gatherData(event: GatherDataEvent.Client) {
            val templates = requireNotNull(System.getProperty(TEMPLATES_PROPERTY)) {
                "the data run sets $TEMPLATES_PROPERTY to the Texture templates folder"
            }
            event.createProvider { output -> TextureProvider(output, Path(templates)) }
        }
    }
}
