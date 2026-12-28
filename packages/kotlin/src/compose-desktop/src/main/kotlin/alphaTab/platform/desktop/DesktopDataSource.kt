@file:OptIn(ExperimentalUnsignedTypes::class)

package alphaTab.platform.desktop

import alphaTab.AlphaTabSource
import alphaTab.AlphaTabSourceKind
import alphaTab.core.ecmaScript.Uint8Array
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * The binary data sources `load` and `loadSoundFont` accept on the desktop: byte arrays, input streams, functions
 * opening an input stream, [File]s, and URI strings. A string without a scheme is the path of a file if it is
 * absolute, otherwise the path of a resource of the classpath (an asset), like `samples/song.gp`.
 */
internal object DesktopDataSource {
    private const val TIMEOUT_MILLIS = 30_000
    private val schemePattern = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")

    /**
     * Returns a function reading [data], or `null` if [data] is not a supported source. Input streams are read
     * before this function returns, so the caller keeps owning them; the returned function may run on any thread.
     */
    fun reader(data: Any?): (() -> Uint8Array)? = when (data) {
        is Uint8Array -> {
            { data }
        }

        is ByteArray -> {
            { Uint8Array(data) }
        }

        is UByteArray -> {
            { Uint8Array(data) }
        }

        is InputStream -> {
            val bytes = data.readBytes()
            ({ Uint8Array(bytes) })
        }

        is Function0<*> -> {
            { Uint8Array((data() as InputStream).use { it.readBytes() }) }
        }

        is File -> {
            { Uint8Array(data.readBytes()) }
        }

        is URI -> stringReader(data.toString())

        is URL -> stringReader(data.toString())

        is String -> stringReader(data)

        is AlphaTabSource -> if (data.kind == AlphaTabSourceKind.Asset) {
            stringReader(data.value as String, forceResource = true)
        } else {
            reader(data.value)
        }

        else -> null
    }

    /** Whether reading [data] needs I/O (files, resources, network). */
    fun isDeferred(data: Any?): Boolean =
        data is File || data is URI || data is URL || data is String || data is AlphaTabSource || data is Function0<*>

    /** The bytes of the classpath resource at [path] (leading slash optional), `null` if it is missing. */
    fun readResource(path: String): ByteArray? =
        DesktopDataSource::class.java.getResourceAsStream("/" + path.trimStart('/'))?.use { it.readBytes() }

    private fun stringReader(path: String, forceResource: Boolean = false): (() -> Uint8Array)? {
        val scheme = schemePattern.find(path)?.groupValues?.get(1)?.lowercase()
        // a single letter is a Windows drive, not a scheme
        if (forceResource || scheme == null || scheme.length == 1) {
            if (!forceResource && (path.startsWith("/") || File(path).isAbsolute)) {
                val file = File(path)
                return { Uint8Array(file.readBytes()) }
            }
            return {
                Uint8Array(readResource(path) ?: throw FileNotFoundException("Resource not found: $path"))
            }
        }
        return when (scheme) {
            "file" -> File(URI(path)).let { file ->
                { Uint8Array(file.readBytes()) }
            }

            "http", "https" -> {
                {
                    val connection = URL(path).openConnection() as HttpURLConnection
                    connection.connectTimeout = TIMEOUT_MILLIS
                    connection.readTimeout = TIMEOUT_MILLIS
                    Uint8Array(connection.inputStream.use { it.readBytes() })
                }
            }

            else -> null
        }
    }
}
