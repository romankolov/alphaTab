package alphaTab.platform.desktop

import alphaTab.AlphaTabApi
import alphaTab.AlphaTabSource
import alphaTab.ControlDefaults
import alphaTab.PlayerMode
import alphaTab.compose.AlphaTabScroller
import alphaTab.platform.hosted.SurfaceConnection
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Renders a score with the Skia engine of the desktop and checks the partials the surface model
 * receives. The engine raises its events on the AWT event queue; the test waits for the render.
 *
 * The score is laid out for a viewport, as a Compose host provides it: the surface takes its root
 * width from the scroll port of the connection, and the engine skips a render without a width.
 */
class DesktopRenderTest {
    @Test
    fun aScoreProducesPartials() {
        val settings = ControlDefaults.createSettings()
        settings.core.useWorkers = false
        settings.player.playerMode = PlayerMode.Disabled
        val api = AlphaTabApi(settings)
        val scroller = AlphaTabScroller()
        val connection = SurfaceConnection(scroller, DesktopRenderImages)
        try {
            scroller.density = 1.0
            scroller.setViewport(1000, 800)
            assertTrue("The surface did not attach", connection.connect(api.surface, 1.0))

            val rendered = CountDownLatch(1)
            var error: Throwable? = null
            api.renderFinished.on { rendered.countDown() }
            api.error.on { error = it }
            api.load(AlphaTabSource.tex("\\title 'Desktop' \\tempo 120 :4 C4.4 D4 E4 F4 | G4.2 A4"))
            assertTrue("The score did not render: $error", rendered.await(120, TimeUnit.SECONDS))
            assertTrue(api.surface.renderSurface.count > 0)
        } finally {
            connection.disconnect()
            api.destroy()
        }
    }
}
