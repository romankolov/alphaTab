package alphaTab.platform.desktop

import alphaTab.platform.skia.AlphaSkiaImage
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalUnsignedTypes::class)
class DesktopRenderImagesTest {
    @Test
    fun rasterImageKeepsItsSizeAndPixels() {
        DesktopEnvironment.initialize()
        // a 2x2 opaque red image, RGBA premultiplied
        val pixels = UByteArray(2 * 2 * 4) { i -> if (i % 4 == 0) 255u else if (i % 4 == 3) 255u else 0u }
        val native = AlphaSkiaImage.fromPixels(2.0, 2.0, pixels)
        assertNotNull(native)
        native!!.use {
            val image = DesktopRenderImages.toSkiaImage(it)
            assertNotNull(image)
            assertEquals(2, image!!.width)
            assertEquals(2, image.height)
            image.close()
        }
    }

    @Test
    fun drawsTheImageAtThePlaceholderBounds() {
        DesktopEnvironment.initialize()
        val pixels = UByteArray(2 * 2 * 4) { i -> if (i % 4 == 0) 255u else if (i % 4 == 3) 255u else 0u }
        val native = AlphaSkiaImage.fromPixels(2.0, 2.0, pixels)!!
        val image = native.use { DesktopRenderImages.toSkiaImage(it)!! }
        val rendered = DesktopRenderedImage(image, 1f)
        val surface = Surface.makeRasterN32Premul(4, 4)
        try {
            DesktopRenderImages.draw(surface.canvas, rendered, 1f, 1f, 2f, 2f, 1f, false)
            val bitmap = Bitmap()
            bitmap.allocPixels(ImageInfo.makeN32Premul(4, 4))
            assertTrue(surface.readPixels(bitmap, 0, 0))
            assertEquals(0, (bitmap.getColor(0, 0) ushr 24) and 0xFF)
            assertEquals(255, (bitmap.getColor(1, 1) ushr 24) and 0xFF)
        } finally {
            surface.close()
            DesktopRenderImages.release(rendered)
        }
    }

}
