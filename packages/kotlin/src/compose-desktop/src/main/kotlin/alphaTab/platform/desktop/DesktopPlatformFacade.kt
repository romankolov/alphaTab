@file:OptIn(ExperimentalUnsignedTypes::class)

package alphaTab.platform.desktop

import alphaTab.AlphaTabApiBase
import alphaTab.EventEmitter
import alphaTab.EventEmitterOfT
import alphaTab.IEventEmitter
import alphaTab.Logger
import alphaTab.core.ecmaScript.Error
import alphaTab.importer.ScoreLoader
import alphaTab.model.Score
import alphaTab.platform.IPlatformFacade
import alphaTab.platform.InitialSource
import alphaTab.platform.jvm.JavaSynthPlayerOutputFactory
import alphaTab.platform.jvm.JavaThreadAlphaTabRendererWorker
import alphaTab.platform.jvm.MediaPlayerSoundFont
import alphaTab.platform.worker.AlphaTabWorkerScoreRenderer
import alphaTab.rendering.IScoreRenderer
import alphaTab.rendering.RenderFinishedEventArgs
import alphaTab.synth.AlphaSynth
import alphaTab.synth.ExternalMediaSynthOutput
import alphaTab.synth.IAlphaSynth
import alphaTab.synth.IAudioExporterWorker
import alphaTab.synth.JavaSoundSynthDevice
import alphaTab.synth.createWithAudioDevice
import alphaTab.synth.player.SynthPlayerFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.swing.SwingUtilities

/**
 * The platform services of the desktop API objects, independent of the window displaying them.
 *
 * It is the platform facade of the Android control with the desktop services in its place: the UI thread is the
 * AWT event dispatch thread Compose runs on, the audio output is a `javax.sound.sampled` line, and the data is read
 * from files, resources, URLs and streams (see [DesktopDataSource]). A backing track player follows an Android
 * media player and has no desktop counterpart, so [createBackingTrackPlayer] returns `null`.
 */
internal class DesktopPlatformFacade<TSettings> : IPlatformFacade<TSettings> {
    private val _scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var _isDestroyed = false

    /** The dispatcher reading and parsing the data of `load` and `loadSoundFont`. */
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    /** Counts the loads; a finished read only applies if no later load started. */
    private var _loadId = 0
    private var _pendingLoad: Job? = null

    private lateinit var _api: AlphaTabApiBase<TSettings>

    override val resizeThrottle: Double
        get() = 25.0

    override val areWorkersSupported: Boolean
        get() = true

    override val canRender: Boolean
        get() = true

    override val canRenderChanged: IEventEmitter = EventEmitter()

    override val isUiThread: Boolean
        get() = SwingUtilities.isEventDispatchThread()

    override fun initialize(api: AlphaTabApiBase<TSettings>) {
        _api = api
        // a score displayed by any means supersedes the read of a pending load
        api.scoreLoaded.on { cancelPendingLoad() }
    }

    override fun destroy() {
        _isDestroyed = true
        _scope.cancel()
    }

    override fun createWorkerRenderer(): IScoreRenderer {
        val worker = JavaThreadAlphaTabRendererWorker(this::postToUi)
        return AlphaTabWorkerScoreRenderer(_api.settings, worker, _api.surface.renderScale)
    }

    override fun postToUi(action: () -> Unit) {
        SwingUtilities.invokeLater(action)
    }

    override fun now(): Double = System.nanoTime() / 1_000_000.0

    override fun discardRenderResult(result: RenderFinishedEventArgs) {
        DesktopRenderImages.discard(result)
    }

    override fun initialSource(): InitialSource? = null

    override fun triggerEvent(name: String, details: Any?, nativeEvent: Any?) {
        // Kotlin code receives the events through the emitters of the API object.
    }

    /**
     * The outputs of the players and audio exporters: synthesis threads replying on the UI thread, synthesized
     * playback on a [JavaSoundSynthDevice].
     */
    private val _synthOutputs: JavaSynthPlayerOutputFactory by lazy {
        JavaSynthPlayerOutputFactory(this::postToUi) { sink, sampleRate ->
            JavaSoundSynthDevice(sink, sampleRate)
        }
    }

    override fun createWorkerPlayer(): IAlphaSynth {
        val player = AlphaSynth.createWithAudioDevice(_api.settings, this::postToUi) { sink, sampleRate ->
            JavaSoundSynthDevice(sink, sampleRate)
        }
        player.ready.on {
            val soundFont = DesktopEnvironment.readDefaultSoundFont()
            if (soundFont != null) {
                player.loadSoundFont(soundFont, false)
            } else {
                Logger.info("AlphaSynth", "No default SoundFont found; the synthesizer plays once a SoundFont is loaded")
            }
        }
        return player
    }

    /** A player following a media; plays the song with the default sound font in the mixed player modes. */
    private fun withDefaultSoundFont(player: IAlphaSynth): IAlphaSynth =
        MediaPlayerSoundFont.loadWhenReady(player, _api.settings, this::postToUi) {
            DesktopEnvironment.readDefaultSoundFont()
        }

    override fun createWorkerAudioExporter(synth: IAlphaSynth?): IAudioExporterWorker {
        return SynthPlayerFactory.createAudioExporter(_synthOutputs, synth)
    }

    override fun createBackingTrackPlayer(): IAlphaSynth? {
        // backing tracks play through the media player of Android; the desktop has no counterpart
        return null
    }

    override fun createExternalMediaPlayer(): IAlphaSynth {
        return withDefaultSoundFont(
            SynthPlayerFactory.createExternalPlayer(_synthOutputs, ExternalMediaSynthOutput(), _api.settings)
        )
    }

    override fun beginInvoke(action: () -> Unit) {
        // post to "own" event loop if running inside worker
        val renderWorker = JavaThreadAlphaTabRendererWorker.currentThreadWorker
        if (renderWorker != null) {
            renderWorker.postToWorker(action)
            return
        }
        postToUi(action)
    }

    // The delay runs off the UI thread; only the action is posted to it.
    override fun throttle(action: () -> Unit, delay: Double): () -> Unit {
        var job: Job? = null
        return {
            job?.cancel()
            @Suppress("AssignedValueIsNeverRead")
            job = _scope.launch {
                delay(delay.toLong())
                postToUi(action)
            }
        }
    }

    /**
     * Loads a score from [data]: a [Score], bytes, an input stream, a function opening one, a [java.io.File], a
     * URL or URI, a path or a resource (see [DesktopDataSource]). Everything but a [Score] is read and parsed on the
     * [ioDispatcher], and [success] or [error] is posted to the UI thread. A new load cancels the read of a pending
     * one.
     */
    override fun load(
        data: Any?,
        success: (arg1: Score) -> Unit,
        error: (arg1: Error) -> Unit
    ): Boolean {
        if (data is Score) {
            cancelPendingLoad()
            success(data)
            return true
        }

        val read = DesktopDataSource.reader(data) ?: return false
        val settings = _api.settings
        cancelPendingLoad()
        val loadId = _loadId
        fun complete(apply: () -> Unit) {
            postToUi {
                if (!_isDestroyed && loadId == _loadId) {
                    _pendingLoad = null
                    apply()
                }
            }
        }
        _pendingLoad = _scope.launch(ioDispatcher) {
            val score = try {
                ScoreLoader.loadScoreFromBytes(read(), settings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                complete { error(e) }
                return@launch
            }
            complete { success(score) }
        }
        return true
    }

    /** Cancels a pending read and drops its result; later loads are not affected. */
    private fun cancelPendingLoad() {
        _loadId++
        val pending = _pendingLoad ?: return
        _pendingLoad = null
        pending.cancel()
    }

    override fun loadSoundFont(data: Any?, append: Boolean): Boolean {
        val player = _api.player ?: return false
        val read = DesktopDataSource.reader(data) ?: return false
        if (!DesktopDataSource.isDeferred(data)) {
            player.loadSoundFont(read(), append)
            return true
        }

        _scope.launch(ioDispatcher) {
            val bytes = try {
                read()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                postToUi {
                    if (!_isDestroyed) {
                        (player.soundFontLoadFailed as EventEmitterOfT<Error>).trigger(e)
                    }
                }
                return@launch
            }
            postToUi {
                if (!_isDestroyed) {
                    _api.player?.loadSoundFont(bytes, append)
                }
            }
        }
        return true
    }
}
