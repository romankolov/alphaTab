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
 * The image of a rendered partial on the desktop: the Skia image the Compose canvas draws, and the
 * raster density it was rendered at.
 * @since 1.11.0
 */
public class RenderedImage internal constructor(
    internal val image: Image,
    public val renderScale: Float
)

/**
 * The rendered partials as the desktop hosts draw them: the conversion of render results into
 * [RenderedImage]s, their release and their drawing on the Skia canvas of Compose. It is the image
 * adapter of the desktop control; images of hidden partials are released at once.
 * @since 1.11.0
 */
public object DesktopRenderImages : IRenderImageAdapter {
    /**
     * Takes the raw result of [result] and returns its [RenderedImage], or `null` for results that
     * are no raster image (e.g. of the SVG engine), which are freed.
     */
    override fun create(result: RenderFinishedEventArgs): RenderedImage? {
        val raw = result.renderResult
        result.renderResult = null
        if (raw !is AlphaSkiaImage) {
            discardRaw(raw)
            return null
        }
        val image = try {
            toSkiaImage(raw)
        } finally {
            raw.close()
        }
        return if (image == null) null else RenderedImage(image, result.renderScale.toFloat())
    }

    /** Frees an image returned by [create]. */
    override fun release(image: Any?) {
        (image as? RenderedImage)?.image?.close()
    }

    /** Frees the raw result of [result] which no host takes. */
    public fun discard(result: RenderFinishedEventArgs) {
        discardRaw(result.renderResult)
        result.renderResult = null
    }

    /**
     * Draws [image] at its own size at the placeholder bounds [left], [top], [width] and [height]
     * (device pixels). [coordinateScale] is the density of the host. A [isStale] image, rendered at
     * another density or for an older layout, is clipped to the bounds, so it never covers other
     * placeholders.
     */
    public fun draw(
        canvas: Canvas,
        image: Any?,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        coordinateScale: Float,
        isStale: Boolean
    ) {
        val rendered = image as? RenderedImage ?: return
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
        canvas.drawImage(rendered.image, 0f, 0f, null)
        canvas.restore()
    }

    private fun discardRaw(raw: Any?) {
        if (raw is AutoCloseable) {
            raw.close()
        }
    }

    /**
     * Copies the pixels of an alphaSkia image into a Skia image of the Compose runtime. The pixels
     * are premultiplied RGBA, the layout the Android control copies them into its bitmaps with.
     */
    private fun toSkiaImage(image: AlphaSkiaImage): Image? {
        val width = image.width.toInt()
        val height = image.height.toInt()
        val pixels = image.readPixels() ?: return null
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        return Image.makeRaster(info, pixels.asByteArray(), width * 4)
    }
}
