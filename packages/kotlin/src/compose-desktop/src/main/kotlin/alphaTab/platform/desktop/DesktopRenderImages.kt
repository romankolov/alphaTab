@file:OptIn(ExperimentalUnsignedTypes::class)

package alphaTab.platform.desktop

import alphaTab.platform.hosted.IRenderImageAdapter
import alphaTab.platform.skia.AlphaSkiaImage
import alphaTab.rendering.RenderFinishedEventArgs
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect

/**
 * A rendered partial as a Skia image, and the raster density it was rendered at.
 */
internal class DesktopRenderedImage(val image: Image, val renderScale: Float)

/**
 * The rendered partials as the desktop control draws them: the conversion of the alphaSkia render results into Skia
 * images, their release and their drawing onto the Skia canvas of Compose. It is the image adapter of the desktop
 * control; images of hidden partials are released at once.
 */
internal object DesktopRenderImages : IRenderImageAdapter {
    /**
     * Takes the raw result of [result] and returns its [DesktopRenderedImage], or `null` for results that are no
     * raster image (e.g. of the SVG engine), which are freed.
     */
    override fun create(result: RenderFinishedEventArgs): DesktopRenderedImage? {
        val raw = result.renderResult
        result.renderResult = null
        val image = when (raw) {
            is AlphaSkiaImage -> raw.use { toSkiaImage(it) }
            else -> {
                (raw as? AutoCloseable)?.close()
                null
            }
        } ?: return null
        return DesktopRenderedImage(image, result.renderScale.toFloat())
    }

    /** Frees an image returned by [create]. */
    override fun release(image: Any?) {
        (image as? DesktopRenderedImage)?.image?.close()
    }

    /** Frees the raw result of [result] which no host takes. */
    fun discard(result: RenderFinishedEventArgs) {
        (result.renderResult as? AutoCloseable)?.close()
        result.renderResult = null
    }

    /**
     * Draws [image] at its own size at the placeholder bounds [left], [top], [width] and [height] (device pixels).
     * [coordinateScale] is the density of the host. A [isStale] image, rendered at another density or for an older
     * layout, is clipped to the bounds, so it never covers other placeholders.
     */
    fun draw(
        canvas: Canvas,
        image: Any?,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        coordinateScale: Float,
        isStale: Boolean
    ) {
        val rendered = image as? DesktopRenderedImage ?: return
        if (rendered.renderScale <= 0f) {
            return
        }
        val factor = coordinateScale / rendered.renderScale
        canvas.save()
        if (isStale) {
            canvas.clipRect(Rect.makeXYWH(left, top, width, height))
        }
        canvas.translate(left, top)
        if (factor != 1f) {
            canvas.scale(factor, factor)
        }
        canvas.drawImage(rendered.image, 0f, 0f)
        canvas.restore()
    }

    /**
     * Copies the pixels of [image] (RGBA, premultiplied, as alphaSkia reads them) into a Skia image.
     */
    internal fun toSkiaImage(image: AlphaSkiaImage): Image? {
        val pixels = image.readPixels() ?: return null
        val width = image.width.toInt()
        val height = image.height.toInt()
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        return Image.makeRaster(info, pixels.asByteArray(), width * 4)
    }
}
