package alphaTab.platform.desktop

import alphaTab.AlphaTabApi
import alphaTab.AlphaTabSource
import alphaTab.ControlDefaults
import alphaTab.PlayerMode
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Renders a score with the Skia engine of the desktop and checks the partials the surface model
 * receives. The engine raises its events on the AWT event queue; the test waits for the render.
 */
class DesktopRenderTest {
    @Test
    fun aScoreProducesPartials() {
        val settings = ControlDefaults.createSettings()
        settings.core.useWorkers = false
        settings.player.playerMode = PlayerMode.Disabled
        val api = AlphaTabApi(settings)
        try {
            val rendered = CountDownLatch(1)
            api.renderFinished.on { rendered.countDown() }
            api.load(AlphaTabSource.tex("\\title 'Desktop' \\tempo 120 :4 C4.4 D4 E4 F4 | G4.2 A4"))
            assertTrue("The score did not render", rendered.await(120, TimeUnit.SECONDS))
            assertTrue(api.surface.renderSurface.count > 0)
        } finally {
            api.destroy()
        }
    }
}
