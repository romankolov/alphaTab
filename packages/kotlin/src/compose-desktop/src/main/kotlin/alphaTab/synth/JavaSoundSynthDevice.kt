package alphaTab.synth

import alphaTab.Logger
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine
import kotlin.math.max
import kotlin.math.min

/**
 * The desktop device of the synthesizer player: a `javax.sound.sampled` [SourceDataLine] playing the ring of the
 * synthesis thread as 16-bit stereo PCM. A write loop pulls one quantum from the [SynthAudioSink] and writes it to
 * the line, which blocks and so paces the loop at the device rate. After every write the loop reports the frames
 * pulled from the sink but not yet played by the line as the sink's output latency, so reported positions follow the
 * audible audio.
 *
 * Selecting another output device reopens the line on the write thread with the next quantum.
 *
 * @param sink Ring of the synthesis worker.
 * @param sampleRate Sample rate the worker renders at (Hz).
 * @param quantumFrames Frames per write.
 */
internal class JavaSoundSynthDevice(
    private val sink: SynthAudioSink,
    private val sampleRate: Int,
    private val quantumFrames: Int = 512
) : ISynthAudioDevice {
    private val _format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
    private val _floats = FloatArray(quantumFrames * 2)
    private val _bytes = ByteArray(quantumFrames * 4)
    private val _lock = Any()
    private val _stopped = AtomicBoolean(false)

    @Volatile
    private var _line: SourceDataLine? = null

    @Volatile
    private var _selected: ISynthOutputDevice? = null

    @Volatile
    private var _reopen = false
    private var _closed = false
    private val _thread: Thread = Thread({ writeLoop() }, "alphaSynth javax.sound output").apply {
        isDaemon = true
    }

    init {
        _thread.start()
    }

    override suspend fun enumerateOutputDevices(): alphaTab.collections.List<ISynthOutputDevice> =
        alphaTab.collections.List(outputMixers().map { JavaSoundOutputDevice(it.name, it.name) })

    override suspend fun setOutputDevice(device: ISynthOutputDevice?) {
        synchronized(_lock) {
            if (_closed) {
                return
            }
            _selected = device
            _reopen = true
        }
    }

    override suspend fun getOutputDevice(): ISynthOutputDevice? = _selected

    override fun close() {
        synchronized(_lock) {
            if (_closed) {
                return
            }
            _closed = true
        }
        _stopped.set(true)
        // unblocks a write waiting for the line
        _line?.let {
            it.flush()
            it.stop()
        }
        _thread.join(1000)
    }

    private fun outputMixers(): List<Mixer.Info> {
        val lineInfo = DataLine.Info(SourceDataLine::class.java, _format)
        return AudioSystem.getMixerInfo().filter { info ->
            try {
                AudioSystem.getMixer(info).isLineSupported(lineInfo)
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun open(): SourceDataLine? {
        val selectedName = _selected?.deviceId
        val lineInfo = DataLine.Info(SourceDataLine::class.java, _format)
        return try {
            val line = if (selectedName == null) {
                AudioSystem.getLine(lineInfo) as SourceDataLine
            } else {
                val mixer = outputMixers().firstOrNull { it.name == selectedName }
                    ?: throw IllegalArgumentException("Unknown output device $selectedName")
                AudioSystem.getMixer(mixer).getLine(lineInfo) as SourceDataLine
            }
            // about a tenth of a second of audio ahead of the device
            line.open(_format, max(quantumFrames * 4 * 4, (sampleRate * 4 * 0.1).toInt()))
            line.start()
            line
        } catch (e: Throwable) {
            Logger.warning("AlphaSynth", "Could not open the audio output: ${e.message}")
            null
        }
    }

    private fun writeLoop() {
        var line: SourceDataLine? = null
        var framesRead = 0L
        try {
            line = open()
            _line = line
            while (!_stopped.get()) {
                if (_reopen) {
                    synchronized(_lock) { _reopen = false }
                    line?.close()
                    line = open()
                    _line = line
                }

                sink.read(_floats, 0, quantumFrames)
                framesRead += quantumFrames
                toPcm16()

                val current = line
                if (current == null) {
                    // no device: keep the ring drained at the device rate, so positions still advance
                    Thread.sleep(quantumFrames * 1000L / sampleRate)
                    sink.outputLatencyFrames = quantumFrames
                    continue
                }
                current.write(_bytes, 0, _bytes.size)
                val played = current.framePosition.toLong()
                val pending = framesRead - played
                sink.outputLatencyFrames = min(max(pending, 0L), Int.MAX_VALUE.toLong()).toInt() +
                    current.bufferSize / 4
            }
        } catch (e: Throwable) {
            if (!_stopped.get()) {
                Logger.warning("AlphaSynth", "The audio output stopped: ${e.message}")
            }
        } finally {
            _line = null
            line?.close()
        }
    }

    /** Converts the interleaved float frames of the sink into 16-bit little endian PCM. */
    private fun toPcm16() {
        for (i in _floats.indices) {
            val v = (_floats[i].coerceIn(-1f, 1f) * 32767f).toInt()
            _bytes[i * 2] = (v and 0xFF).toByte()
            _bytes[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
    }
}

/** An output device of the desktop mixers, selected by its name. */
private class JavaSoundOutputDevice(override val deviceId: String, override val label: String) : ISynthOutputDevice {
    override val isDefault: Boolean = false
}
