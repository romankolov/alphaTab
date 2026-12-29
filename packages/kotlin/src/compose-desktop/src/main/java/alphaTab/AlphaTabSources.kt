package alphaTab

import alphaTab.collections.DoubleList
import alphaTab.core.ecmaScript.Uint8Array
import alphaTab.model.Track
import java.io.InputStream
import java.net.URI

/**
 * A file behind a URI: `file:`, or `http(s):`. A string without a scheme is a path of the file
 * system, see [AlphaTabSource.url] with a string. The file is read and parsed off the UI thread;
 * sources are equal when their URI strings are.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.url(uri: URI): AlphaTabSource = url(uri.toString())

/**
 * The content of a stream [open] returns, e.g. of a download or an own resource. [open] is called
 * off the UI thread and the stream is closed afterwards. Two sources are equal when they hold the
 * same function instance.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.open(open: () -> InputStream): AlphaTabSource = platform(open)

/**
 * The content of a file in any format alphaTab reads, see [AlphaTabSource.bytes]. The array must not
 * change afterwards.
 * @since 1.11.0
 */
public fun AlphaTabSource.Companion.bytes(data: ByteArray): AlphaTabSource = bytes(Uint8Array(data))

/**
 * The tracks with the given indexes (`Track.index`), see [TrackSelection.indexes].
 * @since 1.11.0
 */
public fun TrackSelection.Companion.indexes(vararg indexes: Int): TrackSelection =
    TrackSelection.indexes(indexes.asIterable())

/**
 * The tracks with the given indexes (`Track.index`), see [TrackSelection.indexes].
 * @since 1.11.0
 */
public fun TrackSelection.Companion.indexes(indexes: Iterable<Int>): TrackSelection =
    TrackSelection.indexes(DoubleList().also { list -> indexes.forEach { list.push(it.toDouble()) } })

/**
 * The given tracks, e.g. tracks picked from `Score.tracks`, see [TrackSelection.tracks].
 * @since 1.11.0
 */
public fun TrackSelection.Companion.tracks(tracks: Iterable<Track>): TrackSelection =
    TrackSelection.indexes(DoubleList().also { list -> tracks.forEach { list.push(it.index) } })
