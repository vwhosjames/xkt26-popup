package dev.xkt26.popup.system

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Plays user-imported local audio files (MP3, M4A, WAV, OGG) WITHOUT requesting
 * Android Audio Focus, so Spotify and YouTube keep playing simultaneously.
 */
class AmbientAudioPlayer(private val context: Context) {

    private var player: MediaPlayer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentUri = MutableStateFlow<String?>(null)
    val currentUri: StateFlow<String?> = _currentUri.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun play(
        uriString: String,
        volumePercent: Int,
        loop: Boolean
    ): Boolean {
        stop()
        _lastError.value = null
        return runCatching {
            val uri = Uri.parse(uriString)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = loop
                val vol = (volumePercent.coerceIn(0, 100) / 100f)
                setVolume(vol, vol)
                setOnCompletionListener {
                    if (!isLooping) {
                        _isPlaying.value = false
                    }
                }
                setOnErrorListener { _, _, _ ->
                    _lastError.value = "Could not play this audio file."
                    stop()
                    true
                }
                prepare()
                start()
            }
            player = mp
            _currentUri.value = uriString
            _isPlaying.value = true
            true
        }.getOrElse { err ->
            _lastError.value = "Unable to open file: ${err.message}"
            _isPlaying.value = false
            false
        }
    }

    fun setVolume(volumePercent: Int) {
        val vol = (volumePercent.coerceIn(0, 100) / 100f)
        runCatching { player?.setVolume(vol, vol) }
    }

    fun setLooping(loop: Boolean) {
        runCatching { player?.isLooping = loop }
    }

    fun stop() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        _isPlaying.value = false
    }
}
