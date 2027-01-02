package dev.xkt26.popup.data

import android.content.Context
import dev.xkt26.popup.domain.AmbientTrack
import dev.xkt26.popup.domain.AppSettings
import dev.xkt26.popup.domain.SoundPreset
import dev.xkt26.popup.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val themeMode = runCatching { ThemeMode.valueOf(themeName ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
        val presetName = prefs.getString(KEY_SOUND_PRESET, SoundPreset.BALANCED.name)
        val soundPreset = runCatching { SoundPreset.valueOf(presetName ?: SoundPreset.BALANCED.name) }
            .getOrDefault(SoundPreset.BALANCED)
        val title = prefs.getString(KEY_CUSTOM_TITLE, AppSettings.DEFAULT_POPUP_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_POPUP_TITLE

        val lastConnected = if (prefs.contains(KEY_LAST_CONNECTED_AT)) {
            prefs.getLong(KEY_LAST_CONNECTED_AT, 0L).takeIf { it > 0L }
        } else {
            null
        }
        val btTimerTrigger = if (prefs.contains(KEY_BT_TIMER_AT)) {
            prefs.getLong(KEY_BT_TIMER_AT, 0L).takeIf { it > System.currentTimeMillis() }
        } else {
            null
        }
        val tracks = decodeTracks(prefs.getString(KEY_AMBIENT_TRACKS, null))

        return AppSettings(
            popupEnabled = prefs.getBoolean(KEY_POPUP_ENABLED, true),
            listenerEnabled = prefs.getBoolean(KEY_LISTENER_ENABLED, true),
            selectedTargetAddress = prefs.getString(KEY_TARGET_ADDRESS, null),
            selectedTargetName = prefs.getString(KEY_TARGET_NAME, null),
            customTitle = title,
            themeMode = themeMode,
            soundPreset = soundPreset,
            autoDismissSeconds = prefs.getInt(
                KEY_AUTO_DISMISS_SECONDS,
                AppSettings.DEFAULT_AUTO_DISMISS_SECONDS
            ).coerceIn(2, 15),
            cooldownSeconds = prefs.getInt(
                KEY_COOLDOWN_SECONDS,
                AppSettings.DEFAULT_COOLDOWN_SECONDS
            ).coerceIn(0, 60),
            lowBatteryAlertEnabled = prefs.getBoolean(KEY_LOW_BATTERY_ALERT, true),
            lowBatteryThreshold = prefs.getInt(
                KEY_LOW_BATTERY_THRESHOLD,
                AppSettings.DEFAULT_LOW_BATTERY_THRESHOLD
            ).coerceIn(5, 50),
            restoreVolumeOnConnect = prefs.getBoolean(KEY_RESTORE_VOLUME, false),
            preferredConnectVolumePercent = prefs.getInt(KEY_PREFERRED_VOLUME, 60).coerceIn(10, 100),
            safeVolumeOnDisconnect = prefs.getBoolean(KEY_SAFE_VOLUME_DISCONNECT, false),
            autoPlayOnConnect = prefs.getBoolean(KEY_AUTO_PLAY, false),
            autoOpenPackage = prefs.getString(KEY_AUTO_OPEN_PKG, null),
            autoOpenAppLabel = prefs.getString(KEY_AUTO_OPEN_LABEL, null),
            lastConnectedAtMillis = lastConnected,
            ambientTracks = tracks,
            selectedAmbientUri = prefs.getString(KEY_AMBIENT_SELECTED_URI, null),
            ambientVolumePercent = prefs.getInt(KEY_AMBIENT_VOLUME, 55).coerceIn(0, 100),
            ambientLoop = prefs.getBoolean(KEY_AMBIENT_LOOP, true),
            btTimerTriggerAtMillis = btTimerTrigger
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_POPUP_ENABLED, next.popupEnabled)
            .putBoolean(KEY_LISTENER_ENABLED, next.listenerEnabled)
            .putString(KEY_TARGET_ADDRESS, next.selectedTargetAddress)
            .putString(KEY_TARGET_NAME, next.selectedTargetName)
            .putString(KEY_CUSTOM_TITLE, next.customTitle.ifBlank { AppSettings.DEFAULT_POPUP_TITLE })
            .putString(KEY_THEME_MODE, next.themeMode.name)
            .putString(KEY_SOUND_PRESET, next.soundPreset.name)
            .putInt(KEY_AUTO_DISMISS_SECONDS, next.autoDismissSeconds.coerceIn(2, 15))
            .putInt(KEY_COOLDOWN_SECONDS, next.cooldownSeconds.coerceIn(0, 60))
            .putBoolean(KEY_LOW_BATTERY_ALERT, next.lowBatteryAlertEnabled)
            .putInt(KEY_LOW_BATTERY_THRESHOLD, next.lowBatteryThreshold.coerceIn(5, 50))
            .putBoolean(KEY_RESTORE_VOLUME, next.restoreVolumeOnConnect)
            .putInt(KEY_PREFERRED_VOLUME, next.preferredConnectVolumePercent.coerceIn(10, 100))
            .putBoolean(KEY_SAFE_VOLUME_DISCONNECT, next.safeVolumeOnDisconnect)
            .putBoolean(KEY_AUTO_PLAY, next.autoPlayOnConnect)
            .putString(KEY_AUTO_OPEN_PKG, next.autoOpenPackage)
            .putString(KEY_AUTO_OPEN_LABEL, next.autoOpenAppLabel)
            .putString(KEY_AMBIENT_TRACKS, encodeTracks(next.ambientTracks))
            .putString(KEY_AMBIENT_SELECTED_URI, next.selectedAmbientUri)
            .putInt(KEY_AMBIENT_VOLUME, next.ambientVolumePercent.coerceIn(0, 100))
            .putBoolean(KEY_AMBIENT_LOOP, next.ambientLoop)
            .apply {
                if (next.lastConnectedAtMillis != null) {
                    putLong(KEY_LAST_CONNECTED_AT, next.lastConnectedAtMillis)
                } else {
                    remove(KEY_LAST_CONNECTED_AT)
                }
                if (next.btTimerTriggerAtMillis != null) {
                    putLong(KEY_BT_TIMER_AT, next.btTimerTriggerAtMillis)
                } else {
                    remove(KEY_BT_TIMER_AT)
                }
            }
            .apply()
        _settings.value = load()
    }

    private fun encodeTracks(tracks: List<AmbientTrack>): String {
        val arr = JSONArray()
        for (track in tracks) {
            arr.put(
                JSONObject()
                    .put("uri", track.uri)
                    .put("name", track.name)
            )
        }
        return arr.toString()
    }

    private fun decodeTracks(raw: String?): List<AmbientTrack> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri")
                    val name = obj.optString("name")
                    if (uri.isNotBlank()) add(AmbientTrack(uri = uri, name = name.ifBlank { "Audio" }))
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "xkt26_popup_settings"
        private const val KEY_POPUP_ENABLED = "popup_enabled"
        private const val KEY_LISTENER_ENABLED = "listener_enabled"
        private const val KEY_TARGET_ADDRESS = "target_address"
        private const val KEY_TARGET_NAME = "target_name"
        private const val KEY_CUSTOM_TITLE = "custom_title"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SOUND_PRESET = "sound_preset"
        private const val KEY_AUTO_DISMISS_SECONDS = "auto_dismiss_seconds"
        private const val KEY_COOLDOWN_SECONDS = "cooldown_seconds"
        private const val KEY_LOW_BATTERY_ALERT = "low_battery_alert"
        private const val KEY_LOW_BATTERY_THRESHOLD = "low_battery_threshold"
        private const val KEY_RESTORE_VOLUME = "restore_volume"
        private const val KEY_PREFERRED_VOLUME = "preferred_volume"
        private const val KEY_SAFE_VOLUME_DISCONNECT = "safe_volume_disconnect"
        private const val KEY_AUTO_PLAY = "auto_play"
        private const val KEY_AUTO_OPEN_PKG = "auto_open_pkg"
        private const val KEY_AUTO_OPEN_LABEL = "auto_open_label"
        private const val KEY_LAST_CONNECTED_AT = "last_connected_at"
        private const val KEY_AMBIENT_TRACKS = "ambient_tracks"
        private const val KEY_AMBIENT_SELECTED_URI = "ambient_selected_uri"
        private const val KEY_AMBIENT_VOLUME = "ambient_volume"
        private const val KEY_AMBIENT_LOOP = "ambient_loop"
        private const val KEY_BT_TIMER_AT = "bt_timer_at"
    }
}
