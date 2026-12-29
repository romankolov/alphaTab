@file:OptIn(ExperimentalUnsignedTypes::class)

package alphaTab.platform.desktop

import alphaTab.AlphaTabSource
import alphaTab.AlphaTabSourceKind
import alphaTab.core.ecmaScript.Uint8Array
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.net.URI
import java.net.URL
import java.net.URLConnection

/**
 * The binary data sources `load` and `loadSoundFont` accept on the desktop: byte arrays, input
 * streams, functions opening an input stream (`AlphaTabSource.open`), [URI]s, [File]s, URI and
 * path strings, and asset sources.
 *
 * A URI with the scheme `file:`, `http:` or `https:` is read as such. A string without a scheme is
 * a path of the file system, relative to the working directory of the app. An asset source is a
 * resource of the classpath, e.g. a score bundled with the app. Unlike on Android, a scheme-less
 * string is not an asset: use an asset source for those.
 */
internal object DesktopDataSource {
    private const val TIMEOUT_MILLIS = 30_000

    /**
     * Returns a function reading [data], or `null` if [data] is not a supported source. Input
     * streams are read before this function returns, so the caller keeps owning them; the returned
     * function may run on any thread.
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

        is File -> {
            { Uint8Array(data.readBytes()) }
        }

        is URI -> uriReader(data)

        is String -> uriReader(toUri(data))

        is Function0<*> -> {
            { Uint8Array((data() as InputStream).use { it.readBytes() }) }
        }

        is AlphaTabSource -> when (data.kind) {
            AlphaTabSourceKind.Asset -> assetReader(data.value as String)
            AlphaTabSourceKind.Url -> uriReader(toUri(data.value as String))
            else -> null
        }

        else -> null
    }

    /** Whether reading [data] needs I/O (files, network, classpath resources). */
    fun isDeferred(data: Any?): Boolean =
        data is URI || data is File || data is String || data is AlphaTabSource || data is Function0<*>

    private fun toUri(value: String): URI {
        // a plain path is a file; a path with a scheme (e.g. https://…) is a URI
        val scheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:").find(value)
        return if (scheme == null || value.length <= 2 || value[1] == ':') {
            File(value).toURI()
        } else {
            URI(value)
        }
    }

    private fun uriReader(uri: URI): (() -> Uint8Array) = {
        Uint8Array(read(uri))
    }

    private fun assetReader(path: String): (() -> Uint8Array) {
        val name = path.trimStart('/')
        return {
            val stream = classLoader().getResourceAsStream(name)
                ?: throw FileNotFoundException("Could not find the resource $name on the classpath")
            Uint8Array(stream.use { it.readBytes() })
        }
    }

    private fun read(uri: URI): ByteArray {
        val stream: InputStream = when (uri.scheme?.lowercase()) {
            null, "file" -> File(uri).inputStream()
            "http", "https" -> {
                val connection: URLConnection = URL(uri.toString()).openConnection()
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                connection.getInputStream()
            }

            else -> throw FileNotFoundException("Unsupported URI scheme in $uri")
        }
        return stream.use { it.readBytes() }
    }

    private fun classLoader() = Thread.currentThread().contextClassLoader ?: DesktopDataSource::class.java.classLoader
}
