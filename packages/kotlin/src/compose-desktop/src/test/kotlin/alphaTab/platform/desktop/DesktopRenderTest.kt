package alphaTab.platform.desktop

import alphaTab.AlphaTabApi
import alphaTab.AlphaTabSource
import alphaTab.ControlDefaults
import alphaTab.TrackSelection
import alphaTab.compose.AlphaTabScroller
import alphaTab.platform.hosted.SurfaceConnection
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Renders a score on the desktop with a headless host attached, and checks that the render surface
 * receives partial images for it, as the control does.
 */
class DesktopRenderTest {
    private val score = "\\title \"Partials\"\n.\n:4 C4 D4 E4 F4 |"

    @Test
    fun aScoreIsRenderedToPartials() {
        DesktopEnvironment.initialize()
        // without a window every result is shown: the headless host reports no viewport to load the visible ones
        val settings = ControlDefaults.createSettings()
        settings.core.enableLazyLoading = false
        val api = AlphaTabApi(settings)
        val scroller = AlphaTabScroller().apply {
            setViewport(800, 600)
            setContentSize(800, 600)
        }
        val connection = SurfaceConnection(scroller, DesktopRenderImages)
        try {
            connection.connect(api.surface, 1.0)
            api.sources.apply(AlphaTabSource.tex(score), TrackSelection.first)

            val deadline = System.currentTimeMillis() + 120_000
            fun hasFirstImage() = api.surface.renderSurface.count > 0.0 && api.surface.renderSurface.imageAt(0.0) != null
            while (!hasFirstImage() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50)
            }
            val model = api.surface.renderSurface
            assertTrue("no partials were laid out", model.count > 0.0)
            assertNotNull("the first partial has no image", model.imageAt(0.0))
        } finally {
            connection.disconnect()
            api.destroy()
        }
    }
}
