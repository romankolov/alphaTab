package alphaTab.platform.desktop

import alphaTab.AlphaTabSource
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.nio.file.Files

class DesktopDataSourceTest {
    @Test
    fun bytesAreReadAsTheyAre() {
        val data = byteArrayOf(1, 2, 3)
        val read = DesktopDataSource.reader(data)!!
        assertArrayEquals(data, read().asByteArray())
    }

    @Test
    fun unsupportedValuesHaveNoReader() {
        assertNull(DesktopDataSource.reader(42))
        assertNull(DesktopDataSource.reader(AlphaTabSource.tex("C4.4")))
    }

    @Test
    fun filesAreReadFromThePathAndAreDeferred() {
        val file = Files.createTempFile("alphatab", ".gp").toFile()
        try {
            file.writeBytes(byteArrayOf(9, 8))
            assertTrue(DesktopDataSource.isDeferred(file.path))
            assertArrayEquals(byteArrayOf(9, 8), DesktopDataSource.reader(file.path)!!().asByteArray())
            assertArrayEquals(byteArrayOf(9, 8), DesktopDataSource.reader(file)!!().asByteArray())
        } finally {
            file.delete()
        }
    }

    @Test
    fun urlsAndAssetsHaveReaders() {
        assertNotNull(DesktopDataSource.reader("https://example.com/song.gp"))
        assertNotNull(DesktopDataSource.reader(AlphaTabSource.asset("missing.gp")))
        assertFalse(DesktopDataSource.isDeferred(byteArrayOf()))
    }

    @Test(expected = FileNotFoundException::class)
    fun missingAssetFailsWhenRead() {
        DesktopDataSource.reader(AlphaTabSource.asset("no/such/resource.gp"))!!()
    }

    @Test
    fun theFontsShipWithTheControl() {
        assertNotNull(DesktopEnvironment::class.java.getResourceAsStream(DesktopEnvironment.BRAVURA_RESOURCE))
        assertNotNull(DesktopPlatformFacade::class.java.getResourceAsStream("/alphaTab/default.sf3"))
    }
}
