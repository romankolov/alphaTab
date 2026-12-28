package alphaTab

import alphaTab.core.ecmaScript.Uint8Array
import java.io.File
import java.io.InputStream

/**
 * A file on the disk of the computer, read and parsed off the UI thread. Sources are equal when their URI strings are.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.url(file: File): AlphaTabSource = url(file.toURI().toString())

/**
 * The content of a stream [open] returns, e.g. of a resource or a download. [open] is called off the UI thread and
 * the stream is closed afterwards. Two sources are equal when they hold the same function instance.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.open(open: () -> InputStream): AlphaTabSource = platform(open)

/**
 * The content of a file in any format alphaTab reads, see [AlphaTabSource.bytes]. The array must not change afterwards.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.bytes(data: ByteArray): AlphaTabSource = bytes(Uint8Array(data))
