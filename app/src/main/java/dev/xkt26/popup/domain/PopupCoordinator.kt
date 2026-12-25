package dev.xkt26.popup.domain

class PopupCoordinator(
    private val clockMillis: () -> Long = System::currentTimeMillis
) {
    private val lastShownByAddress = mutableMapOf<String, Long>()

    fun matchesTarget(
        deviceName: String?,
        deviceAddress: String?,
        selectedTargetAddress: String?
    ): Boolean {
        if (!selectedTargetAddress.isNullOrBlank()) {
            return deviceAddress != null &&
                deviceAddress.equals(selectedTargetAddress, ignoreCase = true)
        }
        val normalizedName = deviceName?.trim()?.lowercase() ?: return false
        return DEFAULT_NAME_PATTERNS.any { normalizedName.contains(it) }
    }

    fun normalizeBatteryLevel(rawLevel: Int): Int? {
        return if (rawLevel in 0..100) rawLevel else null
    }

    fun evaluateConnectionTrigger(
        deviceName: String?,
        deviceAddress: String?,
        settings: AppSettings,
        isScreenUnlocked: Boolean,
        hasOverlayPermission: Boolean,
        recordShown: Boolean = true
    ): PopupDecision {
        if (!settings.popupEnabled) {
            return PopupDecision.Skip(SkipReason.POPUP_DISABLED)
        }
        if (!matchesTarget(deviceName, deviceAddress, settings.selectedTargetAddress)) {
            return PopupDecision.Skip(SkipReason.NOT_TARGET_DEVICE)
        }
        if (!isScreenUnlocked) {
            return PopupDecision.Skip(SkipReason.SCREEN_LOCKED)
        }
        if (!hasOverlayPermission) {
            return PopupDecision.Skip(SkipReason.OVERLAY_PERMISSION_MISSING)
        }

        val now = clockMillis()
        val key = (deviceAddress ?: deviceName.orEmpty()).uppercase()
        val cooldownMillis = settings.cooldownSeconds.coerceAtLeast(0) * 1000L
        val lastShown = lastShownByAddress[key]
        if (lastShown != null && (now - lastShown) < cooldownMillis) {
            return PopupDecision.Skip(SkipReason.IN_COOLDOWN)
        }

        if (recordShown) {
            lastShownByAddress[key] = now
        }
        return PopupDecision.Show
    }

    fun resetCooldown(deviceAddress: String? = null) {
        if (deviceAddress == null) {
            lastShownByAddress.clear()
        } else {
            lastShownByAddress.remove(deviceAddress.uppercase())
        }
    }

    fun shouldTriggerLowBatteryAlert(
        batteryPercent: Int?,
        thresholdPercent: Int,
        enabled: Boolean,
        alreadyAlertedThisSession: Boolean
    ): Boolean {
        if (!enabled || alreadyAlertedThisSession || batteryPercent == null) return false
        return batteryPercent in 0..thresholdPercent.coerceIn(5, 50)
    }

    companion object {
        private val DEFAULT_NAME_PATTERNS = listOf("xkt26", "monster")
    }
}
