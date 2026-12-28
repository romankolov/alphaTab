package alphaTab.platform.desktop

import alphaTab.Environment
import alphaTab.EnvironmentPartials
import alphaTab.alphaSkia.AlphaSkiaCanvas
import alphaTab.alphaSkia.AlphaSkiaLinux
import alphaTab.alphaSkia.AlphaSkiaMacOs
import alphaTab.alphaSkia.AlphaSkiaWindows
import alphaTab.core.ecmaScript.Uint8Array
import java.awt.GraphicsEnvironment

/**
 * The one-time initialization of the alphaTab engine on the desktop: the native alphaSkia library of the running
 * operating system, the Bravura music font and the Skia render engine.
 */
@OptIn(ExperimentalUnsignedTypes::class)
internal object DesktopEnvironment {
    private const val BRAVURA_RESOURCE = "/alphaTab/Bravura.otf"

    /** The operating system name as the JVM reports it, e.g. `Windows 11`, `Linux`, `Mac OS X`. */
    val osName: String
        get() = System.getProperty("os.name") ?: "unknown"

    private var _isInitialized = false

    @Synchronized
    fun initialize() {
        if (_isInitialized) {
            return
        }
        _isInitialized = true

        Environment.highDpiFactor = screenScale()

        val os = osName
        when {
            os == "Mac OS X" -> AlphaSkiaMacOs.INSTANCE.initialize()
            os.startsWith("Win") -> AlphaSkiaWindows.INSTANCE.initialize()
            os.startsWith("Linux") -> AlphaSkiaLinux.INSTANCE.initialize()
            else -> throw IllegalStateException("alphaTab does not support the operating system $os")
        }
        AlphaSkiaCanvas.switchToFreeTypeFonts()

        EnvironmentPartials.printHostInfo = { print ->
            print("Operating System: $osName")
            print("Java: ${System.getProperty("java.version")}")
            print("Screen Scale: ${Environment.highDpiFactor}")
        }

        val bravura = DesktopDataSource.readResource(BRAVURA_RESOURCE)
            ?: throw IllegalStateException("The music font $BRAVURA_RESOURCE is missing from the classpath")
        Environment.enableAlphaSkia(bravura.asUByteArray(), null)
    }

    /** The scale of the default screen, `1.0` on headless systems. */
    private fun screenScale(): Double = try {
        GraphicsEnvironment.getLocalGraphicsEnvironment()
            .defaultScreenDevice.defaultConfiguration.defaultTransform.scaleX
    } catch (_: Throwable) {
        1.0
    }

    /** The default SoundFont bytes of the `alphaTab-soundfont` resources, `null` if they are not bundled. */
    fun readDefaultSoundFont(): Uint8Array? = DesktopDataSource.readResource(DEFAULT_SOUND_FONT_RESOURCE)?.let {
        Uint8Array(it)
    }

    private const val DEFAULT_SOUND_FONT_RESOURCE = "/alphaTab/default.sf3"
}
