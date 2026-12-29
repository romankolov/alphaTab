package alphaTab.compose

import alphaTab.AlphaTabSource
import alphaTab.core.ecmaScript.Uint8Array
import alphaTab.url
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveableStateTest {
    private val scope = object : SaverScope {
        override fun canBeSaved(value: Any): Boolean = true
    }

    private fun <T> roundTrip(saver: Saver<T, Any>, value: T): T? {
        val saved = with(saver) { scope.save(value) } ?: return null
        return saver.restore(saved)
    }

    @Test
    fun viewStateRoundTrips() {
        val state = AlphaTabViewState(
            scrollX = 12,
            scrollY = 345,
            tickPosition = 1920.0,
            rangeStartTick = 960.0,
            rangeEndTick = 3840.0,
            isLooping = true,
            playbackSpeed = 0.75
        )
        assertEquals(state, roundTrip(AlphaTabViewState.Saver, state))
        assertEquals(AlphaTabViewState(), roundTrip(AlphaTabViewState.Saver, AlphaTabViewState()))
    }

    private fun assertSameSource(expected: AlphaTabSource, actual: AlphaTabSource?) {
        assertTrue("$expected != $actual", expected.isSameAs(actual))
    }

    @Test
    fun fileUrlAssetAndTexSourcesRoundTrip() {
        val file = File("music/song 1.gp").absoluteFile
        val url = AlphaTabSource.url(file)
        assertSameSource(url, roundTrip(AlphaTabSource.Saver, url))
        assertEquals(file.toURI().toString(), roundTrip(AlphaTabSource.Saver, url)!!.value)
        assertSameSource(AlphaTabSource.asset("a/b.gp"), roundTrip(AlphaTabSource.Saver, AlphaTabSource.asset("a/b.gp")))
        assertSameSource(AlphaTabSource.tex("C4.4"), roundTrip(AlphaTabSource.Saver, AlphaTabSource.tex("C4.4")))
    }

    @Test
    fun bytesAndMissingSourcesAreNotSaved() {
        assertNull(with(AlphaTabSource.Saver) { scope.save(AlphaTabSource.bytes(Uint8Array(byteArrayOf(1)))) })
        assertNull(with(AlphaTabSource.Saver) { scope.save(null) })
    }
}
