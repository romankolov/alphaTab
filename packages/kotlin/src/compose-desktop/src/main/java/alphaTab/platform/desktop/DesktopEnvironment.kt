package alphaTab.platform.desktop

import alphaTab.Environment
import alphaTab.EnvironmentPartials
import alphaTab.alphaSkia.AlphaSkiaCanvas
import alphaTab.alphaSkia.AlphaSkiaLinux
import alphaTab.alphaSkia.AlphaSkiaMacOs
import alphaTab.alphaSkia.AlphaSkiaWindows
import java.awt.GraphicsEnvironment
import java.io.IOException

/**
 * The one-time setup of alphaTab on the desktop: the native Skia library of the operating system,
 * the Bravura music font of the classpath and the screen scale. Every [alphaTab.AlphaTabApi]
 * initializes it on creation; it runs once per JVM.
 */
internal object DesktopEnvironment {
    /** The classpath resource of the Bravura music font, shipped with the control. */
    internal const val BRAVURA_RESOURCE = "/alphaTab/Bravura.otf"

    private var _isInitialized = false

    @Synchronized
    fun initialize() {
        if (_isInitialized) {
            return
        }
        _isInitialized = true

        Environment.highDpiFactor = screenScale()
        initializeNativeSkia()

        val bravura = DesktopEnvironment::class.java.getResourceAsStream(BRAVURA_RESOURCE)
            ?: throw IOException("The music font $BRAVURA_RESOURCE is missing from the classpath")
        val bravuraBytes = bravura.use { it.readBytes() }

        AlphaSkiaCanvas.switchToFreeTypeFonts()
        Environment.enableAlphaSkia(bravuraBytes.asUByteArray(), null)

        EnvironmentPartials.printHostInfo = { print ->
            print("OS: ${System.getProperty("os.name")} ${System.getProperty("os.arch")}")
            print("Java: ${System.getProperty("java.version")}")
            print("Screen scale: ${Environment.highDpiFactor}")
        }
    }

    /** The scale of the primary screen (1.0 without a display, e.g. on a headless CI machine). */
    private fun screenScale(): Double {
        if (GraphicsEnvironment.isHeadless()) {
            return 1.0
        }
        return try {
            GraphicsEnvironment.getLocalGraphicsEnvironment()
                .defaultScreenDevice
                .defaultConfiguration
                .defaultTransform
                .scaleX
        } catch (_: RuntimeException) {
            1.0
        }
    }

    /** Loads the native library of Skia the operating system ships with alphaSkia. */
    private fun initializeNativeSkia() {
        val os = System.getProperty("os.name") ?: "none"
        when {
            os == "Mac OS X" -> AlphaSkiaMacOs.INSTANCE.initialize()
            os.startsWith("Win") -> AlphaSkiaWindows.INSTANCE.initialize()
            os.startsWith("Linux") -> AlphaSkiaLinux.INSTANCE.initialize()
            else -> throw IllegalStateException("Unsupported operating system for alphaTab: $os")
        }
    }
}
