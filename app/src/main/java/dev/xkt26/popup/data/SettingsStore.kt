package dev.xkt26.popup.data

import android.content.Context
import dev.xkt26.popup.domain.AppSettings
import dev.xkt26.popup.domain.SoundPreset
import dev.xkt26.popup.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
            ).coerceIn(0, 60)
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
            .apply()
        _settings.value = load()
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
    }
}
