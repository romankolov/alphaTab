package alphaTab.compose

import alphaTab.AlphaTabApi
import alphaTab.AlphaTabState
import alphaTab.AlphaTabStateProperty
import alphaTab.ControlDefaults
import alphaTab.Settings
import alphaTab.model.Score
import alphaTab.model.Track
import alphaTab.synth.PlaybackRange
import alphaTab.synth.PlayerState
import alphaTab.synth.PositionChangedEventArgs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The engine of an [AlphaTab] and the state it displays, created with [rememberAlphaTabComposeState] or, for an
 * engine the app owns, with the constructor.
 *
 * A state created by [rememberAlphaTabComposeState] lives as long as the composition that remembers it, typically the
 * window: its engine is destroyed when that composition leaves. A state created with the constructor belongs to the
 * app, like its engine: destroy the engine (`api.destroy()`) when it is no longer needed. [AlphaTab] only displays
 * such an engine and never destroys it. The scroll offsets and the playback state are kept in memory only.
 *
 * The flows are read on the UI thread and reflect the events of [api]. Everything not covered here is available on
 * [api], which has the full alphaTab API (`api.tickPosition`, `api.isLooping`, `api.changeTrackMute(…)`, all events …).
 * @since 1.11.0
 */
@Stable
public class AlphaTabComposeState(
    /** The engine: loads, lays out, renders and plays the score. */
    public val api: AlphaTabApi
) {
    private val _values: AlphaTabState = api.state
    private val _score = MutableStateFlow(_values.score)
    private val _playerState = MutableStateFlow(_values.playerState)
    private val _isReadyForPlayback = MutableStateFlow(_values.isReadyForPlayback)
    private val _position = MutableStateFlow(_values.position)
    private val _playbackRange = MutableStateFlow(_values.playbackRange)
    private val _tracks = MutableStateFlow(_values.tracks.toList())
    private val _isRendering = MutableStateFlow(_values.isRendering)
    private val _error = MutableStateFlow(_values.error)

    /** The loaded score, `null` before the first load. */
    public val score: StateFlow<Score?> = _score.asStateFlow()

    /** Whether the player plays or is paused. */
    public val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    /** Whether the sound font and the song are loaded, so [play] starts playback. */
    public val isReadyForPlayback: StateFlow<Boolean> = _isReadyForPlayback.asStateFlow()

    /**
     * The latest playback position the player reported, the start of the song after it is loaded.
     * It updates many times per second while playing; values in between two reads are dropped.
     */
    public val position: StateFlow<PositionChangedEventArgs> = _position.asStateFlow()

    /** The playback range, `null` while the whole song plays. */
    public val playbackRange: StateFlow<PlaybackRange?> = _playbackRange.asStateFlow()

    /** The rendered tracks, empty before the first render. */
    public val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    /** Whether a render of the score is running. */
    public val isRendering: StateFlow<Boolean> = _isRendering.asStateFlow()

    /** The latest error of loading, rendering or playback; `null` again after a score loads. */
    public val error: StateFlow<Throwable?> = _error.asStateFlow()

    internal val scroller: AlphaTabScroller = AlphaTabScroller()


    init {
        _values.changed.on { property ->
            when (property) {
                AlphaTabStateProperty.Score -> _score.value = _values.score
                AlphaTabStateProperty.PlayerState -> _playerState.value = _values.playerState
                AlphaTabStateProperty.IsReadyForPlayback -> _isReadyForPlayback.value = _values.isReadyForPlayback
                AlphaTabStateProperty.Position -> _position.value = _values.position
                AlphaTabStateProperty.PlaybackRange -> _playbackRange.value = _values.playbackRange
                AlphaTabStateProperty.Tracks -> _tracks.value = _values.tracks.toList()
                AlphaTabStateProperty.IsRendering -> _isRendering.value = _values.isRendering
                AlphaTabStateProperty.Error -> _error.value = _values.error
            }
        }
    }

    /**
     * Changes the settings and applies them: runs [block] on the settings of [api], then updates
     * the engine and renders the loaded score once.
     *
     * ```kotlin
     * state.updateSettings { display.scale = 1.2 }
     * ```
     */
    public fun updateSettings(block: Settings.() -> Unit) {
        api.updateSettings { it.block() }
    }

    /** Starts playback, if [isReadyForPlayback]. */
    public fun play() {
        api.play()
    }

    /** Pauses playback. */
    public fun pause() {
        api.pause()
    }

    /** Starts or pauses playback. */
    public fun playPause() {
        api.playPause()
    }

    /** Stops playback and moves to the start of the song or the playback range. */
    public fun stop() {
        api.stop()
    }
}

/**
 * Creates the [AlphaTabComposeState] of an [AlphaTab] and destroys its engine when the composition leaves.
 *
 * New engines start with the player enabled (`PlayerMode.EnabledAutomatic`), playback cursors, seek by tap and
 * playback range selection by long press; [configureSettings] changes these and any other setting before the engine
 * is created. The engine is created once per composition, so a window keeps it while it is shown.
 *
 * ```kotlin
 * Window(onCloseRequest = ::exitApplication) {
 *     val state = rememberAlphaTabComposeState()
 *     AlphaTab(state, Modifier.fillMaxSize(), source = AlphaTabSource.asset("samples/song.gp"))
 * }
 * ```
 *
 * @param configureSettings Prepares the settings of the new engine; change them later with
 *   [AlphaTabComposeState.updateSettings].
 * @since 1.11.0
 */
@Composable
public fun rememberAlphaTabComposeState(
    configureSettings: Settings.() -> Unit = {}
): AlphaTabComposeState {
    val state = remember {
        AlphaTabComposeState(AlphaTabApi(ControlDefaults.createSettings().apply(configureSettings)))
    }
    DisposableEffect(state) {
        onDispose {
            state.api.destroy()
        }
    }
    return state
}
