package dev.xkt26.popup.domain

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class SoundPreset(val label: String) {
    BALANCED("Balanced"),
    SUPER_BASS("Super Bass"),
    VOCAL("Vocal"),
    GAMING("Gaming")
}

data class PairedTarget(
    val address: String,
    val name: String
)

data class AmbientTrack(
    val uri: String,
    val name: String
)

data class AppSettings(
    val popupEnabled: Boolean = true,
    val listenerEnabled: Boolean = true,
    val selectedTargetAddress: String? = null,
    val selectedTargetName: String? = null,
    val customTitle: String = DEFAULT_POPUP_TITLE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val soundPreset: SoundPreset = SoundPreset.BALANCED,
    val autoDismissSeconds: Int = DEFAULT_AUTO_DISMISS_SECONDS,
    val cooldownSeconds: Int = DEFAULT_COOLDOWN_SECONDS,
    val lowBatteryAlertEnabled: Boolean = true,
    val lowBatteryThreshold: Int = DEFAULT_LOW_BATTERY_THRESHOLD,
    val restoreVolumeOnConnect: Boolean = false,
    val preferredConnectVolumePercent: Int = 60,
    val safeVolumeOnDisconnect: Boolean = false,
    val autoPlayOnConnect: Boolean = false,
    val autoOpenPackage: String? = null,
    val autoOpenAppLabel: String? = null,
    val lastConnectedAtMillis: Long? = null,
    val ambientTracks: List<AmbientTrack> = emptyList(),
    val selectedAmbientUri: String? = null,
    val ambientVolumePercent: Int = 55,
    val ambientLoop: Boolean = true,
    val btTimerTriggerAtMillis: Long? = null
) {
    companion object {
        const val DEFAULT_POPUP_TITLE = "Monster Airmars XKT26"
        const val DEFAULT_AUTO_DISMISS_SECONDS = 5
        const val DEFAULT_COOLDOWN_SECONDS = 10
        const val DEFAULT_LOW_BATTERY_THRESHOLD = 20
    }
}

sealed interface PopupDecision {
    data object Show : PopupDecision
    data class Skip(val reason: SkipReason) : PopupDecision
}

enum class SkipReason {
    POPUP_DISABLED,
    NOT_TARGET_DEVICE,
    SCREEN_LOCKED,
    OVERLAY_PERMISSION_MISSING,
    IN_COOLDOWN
}

data class LiveTargetState(
    val connected: Boolean = false,
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    val batteryPercent: Int? = null
)
