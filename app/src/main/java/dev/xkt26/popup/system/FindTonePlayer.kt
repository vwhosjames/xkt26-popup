package dev.xkt26.popup.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a pulsing high-frequency tone on STREAM_MUSIC to help locate connected earbuds
 * that were misplaced within Bluetooth range. Automatically stops after 20 seconds.
 */
class FindTonePlayer {
    @Volatile
    private var playing = false
    private var worker: Thread? = null

    fun isPlaying(): Boolean = playing

    fun start(onStopped: () -> Unit = {}) {
        if (playing) return
        playing = true

        worker = thread(name = "xkt26-find-tone", isDaemon = true) {
            val sampleRate = 44100
            val toneSamples = (sampleRate * 0.28).toInt()
            val gapSamples = (sampleRate * 0.22).toInt()
            val buffer = ShortArray(toneSamples + gapSamples)
            val freq = 2200.0

            for (i in 0 until toneSamples) {
                val env = when {
                    i < 400 -> i / 400.0
                    i > toneSamples - 400 -> (toneSamples - i) / 400.0
                    else -> 1.0
                }
                val sample = sin(2.0 * PI * freq * i / sampleRate) * env * Short.MAX_VALUE * 0.85
                buffer[i] = sample.toInt().toShort()
            }

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setLegacyStreamType(AudioManager.STREAM_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val deadline = System.currentTimeMillis() + MAX_DURATION_MS
                while (playing && System.currentTimeMillis() < deadline) {
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Throwable) {
                // Ignore audio hardware interruptions safely
            } finally {
                playing = false
                runCatching {
                    track?.stop()
                    track?.release()
                }
                onStopped()
            }
        }
    }

    fun stop() {
        playing = false
        worker = null
    }

    companion object {
        private const val MAX_DURATION_MS = 20_000L
    }
}
