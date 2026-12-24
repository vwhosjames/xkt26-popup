package dev.xkt26.popup.system

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.view.KeyEvent
import dev.xkt26.popup.domain.SoundPreset

/**
 * Provides real Android-side playback controls (via AudioManager/AVRCP) and
 * global output EQ / Bass Boost presets (via standard Android AudioEffect APIs).
 */
class AudioEffectsController(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    fun getMediaVolume(): Int = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    fun getMaxMediaVolume(): Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    fun setMediaVolume(level: Int) {
        val clamped = level.coerceIn(0, getMaxMediaVolume())
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
    }

    fun sendMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun playPause() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun nextTrack() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    fun previousTrack() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    /**
     * Applies an Android-side Sound Preset to the global audio output session (0).
     * Returns true if the system accepted the audio effect, false if restricted by OEM/OS.
     */
    fun applyPreset(preset: SoundPreset): Boolean {
        return runCatching {
            val eq = equalizer ?: Equalizer(0, 0).also { equalizer = it }
            val boost = bassBoost ?: BassBoost(0, 0).also { bassBoost = it }

            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            val bands = eq.numberOfBands.toInt()

            eq.enabled = preset != SoundPreset.BALANCED
            boost.enabled = preset == SoundPreset.SUPER_BASS || preset == SoundPreset.GAMING

            for (band in 0 until bands) {
                val targetFraction = when (preset) {
                    SoundPreset.BALANCED -> 0.0f
                    SoundPreset.SUPER_BASS -> when (band) {
                        0 -> 0.75f
                        1 -> 0.45f
                        2 -> 0.0f
                        3 -> 0.1f
                        else -> 0.2f
                    }
                    SoundPreset.VOCAL -> when (band) {
                        0 -> -0.25f
                        1 -> 0.0f
                        2 -> 0.55f
                        3 -> 0.6f
                        else -> 0.2f
                    }
                    SoundPreset.GAMING -> when (band) {
                        0 -> 0.25f
                        1 -> -0.1f
                        2 -> 0.3f
                        3 -> 0.65f
                        else -> 0.55f
                    }
                }
                val level = if (targetFraction >= 0f) {
                    (targetFraction * maxLevel).toInt()
                } else {
                    (-targetFraction * minLevel).toInt()
                }.coerceIn(minLevel, maxLevel).toShort()
                eq.setBandLevel(band.toShort(), level)
            }

            if (boost.strengthSupported) {
                val strength: Short = when (preset) {
                    SoundPreset.SUPER_BASS -> 750
                    SoundPreset.GAMING -> 400
                    else -> 0
                }
                boost.setStrength(strength)
            }
            true
        }.getOrDefault(false)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }
}
