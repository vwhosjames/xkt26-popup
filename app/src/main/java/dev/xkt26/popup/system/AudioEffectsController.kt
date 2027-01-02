package dev.xkt26.popup.system

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import dev.xkt26.popup.domain.SoundPreset

data class EqApplyResult(
    val active: Boolean,
    val engineLabel: String
)

/**
 * Provides real Android-side playback controls (via AudioManager/AVRCP) and
 * global output EQ / Bass Boost presets using DynamicsProcessing (API 28+)
 * with Equalizer + BassBoost fallback.
 */
class AudioEffectsController(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    fun getMediaVolume(): Int = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    fun getMaxMediaVolume(): Int =
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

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

    fun isMusicPlaying(): Boolean = audioManager.isMusicActive

    fun systemEqualizerIntents(): List<Intent> = listOf(
        Intent("com.miui.misound.DIRAC_EQUALIZER").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent("miui.intent.action.DOLBY_GEQ_SETTING").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun multiAudioIntents(): List<Intent> = listOf(
        Intent("miui.intent.action.SOUND_ASSIST").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    /**
     * Applies a clearly audible preset curve on global audio output session 0.
     * Returns an honest status describing which engine succeeded or if the OS blocked it.
     */
    fun applyPreset(preset: SoundPreset): EqApplyResult {
        if (preset == SoundPreset.BALANCED) {
            runCatching { dynamicsProcessing?.enabled = false }
            runCatching { equalizer?.enabled = false }
            runCatching { bassBoost?.enabled = false }
            return EqApplyResult(active = true, engineLabel = "Balanced (flat bypass)")
        }

        // Preferred on Android 9+ (API 28+): DynamicsProcessing 10-band EQ + Limiter
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dpResult = applyWithDynamicsProcessing(preset)
            if (dpResult) {
                runCatching { equalizer?.enabled = false }
                runCatching { bassBoost?.enabled = false }
                return EqApplyResult(
                    active = true,
                    engineLabel = "${preset.label} active (DynamicsProcessing)"
                )
            }
        }

        // Fallback: legacy Equalizer + BassBoost on session 0
        val legacyOk = applyWithLegacyEqualizer(preset)
        return if (legacyOk) {
            EqApplyResult(
                active = true,
                engineLabel = "${preset.label} active (System EQ)"
            )
        } else {
            EqApplyResult(
                active = false,
                engineLabel = "Global EQ blocked by HyperOS — use System EQ"
            )
        }
    }

    private fun applyWithDynamicsProcessing(preset: SoundPreset): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val freqs = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
                val gains = when (preset) {
                    SoundPreset.BALANCED -> FloatArray(10) { 0f }
                    SoundPreset.SUPER_BASS -> floatArrayOf(10f, 9f, 6.5f, 2.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3f)
                    SoundPreset.VOCAL -> floatArrayOf(-5f, -4f, -2f, 1f, 4.5f, 7f, 7.5f, 5.5f, 2.5f, 0.5f)
                    SoundPreset.GAMING -> floatArrayOf(3f, 2f, -2f, -1.5f, 1.5f, 4.5f, 7.5f, 8.5f, 7f, 4.5f)
                }

                val dp = dynamicsProcessing ?: run {
                    val config = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        true, freqs.size,
                        false, 0,
                        false, 0,
                        true
                    ).build()
                    DynamicsProcessing(0, 0, config).also { dynamicsProcessing = it }
                }

                val eq = DynamicsProcessing.Eq(true, true, freqs.size)
                for (i in freqs.indices) {
                    eq.setBand(i, DynamicsProcessing.EqBand(true, freqs[i], gains[i]))
                }
                dp.setPreEqAllChannelsTo(eq)

                val limiter = DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -0.5f, 0f)
                dp.setLimiterAllChannelsTo(limiter)
                dp.enabled = true
                true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    private fun applyWithLegacyEqualizer(preset: SoundPreset): Boolean {
        return runCatching {
            val eq = equalizer ?: Equalizer(0, 0).also { equalizer = it }
            val boost = bassBoost ?: BassBoost(0, 0).also { bassBoost = it }

            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            val bands = eq.numberOfBands.toInt()

            eq.enabled = true
            boost.enabled = preset == SoundPreset.SUPER_BASS || preset == SoundPreset.GAMING

            for (band in 0 until bands) {
                val targetFraction = when (preset) {
                    SoundPreset.BALANCED -> 0.0f
                    SoundPreset.SUPER_BASS -> when (band) {
                        0 -> 1.0f
                        1 -> 0.7f
                        2 -> -0.1f
                        3 -> 0.15f
                        else -> 0.25f
                    }
                    SoundPreset.VOCAL -> when (band) {
                        0 -> -0.5f
                        1 -> -0.1f
                        2 -> 0.85f
                        3 -> 0.9f
                        else -> 0.2f
                    }
                    SoundPreset.GAMING -> when (band) {
                        0 -> 0.35f
                        1 -> -0.25f
                        2 -> 0.45f
                        3 -> 0.95f
                        else -> 0.75f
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
                    SoundPreset.SUPER_BASS -> 1000
                    SoundPreset.GAMING -> 500
                    else -> 0
                }
                boost.setStrength(strength)
            }
            true
        }.getOrDefault(false)
    }

    fun release() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        dynamicsProcessing = null
        equalizer = null
        bassBoost = null
    }
}
