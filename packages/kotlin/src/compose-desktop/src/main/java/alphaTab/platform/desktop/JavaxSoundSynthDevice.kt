package alphaTab.platform.desktop

import alphaTab.synth.ISynthAudioDevice
import alphaTab.synth.ISynthOutputDevice
import alphaTab.synth.SynthAudioSink
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToInt

/**
 * The desktop device of the synthesizer player: a [SourceDataLine] of `javax.sound.sampled` playing
 * the ring of the synthesis thread as 16-bit stereo PCM. The player of the desktop control is
 * created with it through `AlphaSynth.createWithAudioDevice`:
 *
 * ```kotlin
 * AlphaSynth.createWithAudioDevice(settings, postToUi) { sink, sampleRate ->
 *     JavaxSoundSynthDevice(sink, sampleRate)
 * }
 * ```
 *
 * A write loop on its own thread pulls one quantum at a time from the sink and writes it to the line,
 * which paces the loop at the device rate. The device plays from creation to [close]. Only the default
 * output of the system is offered, since the line of `javax.sound.sampled` cannot be routed.
 *
 * @param sink The ring the device plays from.
 * @param sampleRate The sample rate of the ring (Hz).
 * @throws IllegalStateException if the system has no output line for the format.
 */
public class JavaxSoundSynthDevice(
    private val sink: SynthAudioSink,
    sampleRate: Int
) : ISynthAudioDevice {
    private val _format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
    private val _line: SourceDataLine = try {
        AudioSystem.getSourceDataLine(_format)
    } catch (e: IllegalArgumentException) {
        throw IllegalStateException("No audio output line for ${_format}", e)
    }
    private val _lock = Any()
    private val _floats = FloatArray(QUANTUM_FRAMES * 2)
    private val _bytes = ByteArray(QUANTUM_FRAMES * 4)

    @Volatile
    private var _stopped = false
    private var _closed = false
    private var _thread: Thread? = null

    init {
        // about 100 ms of audio buffered in the line, the latency of the device
        _line.open(_format, (sampleRate * _format.frameSize * 0.1).toInt())
        _line.start()
        val thread = Thread({ writeLoop() }, "alphaSynth javax.sound output")
        thread.isDaemon = true
        _thread = thread
        thread.start()
    }

    private fun writeLoop() {
        while (!_stopped) {
            sink.read(_floats, 0, QUANTUM_FRAMES)
            toPcm16(_floats, _bytes)
            // the frames the line still has to play count as the output latency of the ring
            val frameSize = _format.frameSize
            sink.outputLatencyFrames = _line.bufferSize / frameSize + QUANTUM_FRAMES
            _line.write(_bytes, 0, _bytes.size)
        }
    }

    override suspend fun enumerateOutputDevices(): alphaTab.collections.List<ISynthOutputDevice> =
        alphaTab.collections.List<ISynthOutputDevice>().also {
            it.push(SystemOutputDevice)
        }

    /** Only the system output exists: the line is opened on the default device. */
    override suspend fun setOutputDevice(device: ISynthOutputDevice?) {
    }

    override suspend fun getOutputDevice(): ISynthOutputDevice? = SystemOutputDevice

    override fun close() {
        synchronized(_lock) {
            if (_closed) {
                return
            }
            _closed = true
        }
        _stopped = true
        _line.stop()
        _line.flush()
        _thread?.join()
        _thread = null
        _line.close()
    }

    private companion object {
        /** Frames per write of the loop, like the quantum of the Android device. */
        const val QUANTUM_FRAMES = 512

        /** Converts float samples in [-1, 1] to little-endian 16-bit PCM. */
        fun toPcm16(samples: FloatArray, bytes: ByteArray) {
            for (i in samples.indices) {
                val value = (samples[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).roundToInt()
                bytes[i * 2] = value.toByte()
                bytes[i * 2 + 1] = (value shr 8).toByte()
            }
        }
    }
}

/** The default output of the system. */
private object SystemOutputDevice : ISynthOutputDevice {
    override val deviceId: String = "default"
    override val label: String = "System default output"
    override val isDefault: Boolean = true
}
