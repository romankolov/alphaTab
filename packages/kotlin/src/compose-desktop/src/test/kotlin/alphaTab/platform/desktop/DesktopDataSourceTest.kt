package alphaTab.platform.desktop

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopDataSourceTest {
    @Test
    fun bytesAreReadAsTheyAre() {
        val data = byteArrayOf(1, 2, 3)
        assertArrayEquals(data, DesktopDataSource.reader(data)!!().buffer.asByteArray())
    }

    @Test
    fun unsupportedValuesHaveNoReader() {
        assertNull(DesktopDataSource.reader(Any()))
        assertNull(DesktopDataSource.reader(null))
    }

    @Test
    fun resourcesAreFoundOnTheClasspath() {
        val bravura = DesktopDataSource.readResource("alphaTab/Bravura.otf")
        assertNotNull(bravura)
        assertTrue(bravura!!.isNotEmpty())
        assertEquals(null, DesktopDataSource.readResource("alphaTab/does-not-exist.gp"))
    }

    @Test
    fun textSourcesNeedIo() {
        assertTrue(DesktopDataSource.isDeferred("samples/song.gp"))
        assertTrue(!DesktopDataSource.isDeferred(byteArrayOf()))
    }
}
