package dev.xkt26.popup.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupCoordinatorTest {

    @Test
    fun matchesDefaultXkt26AndMonsterNames() {
        val coordinator = PopupCoordinator()

        assertTrue(coordinator.matchesTarget("Monster Airmars XKT26", "AA:BB:CC:11:22:33", null))
        assertTrue(coordinator.matchesTarget("xkt26", "AA:BB:CC:11:22:33", null))
        assertTrue(coordinator.matchesTarget("Monster TWS", "AA:BB:CC:11:22:33", null))
        assertFalse(coordinator.matchesTarget("AirPods Pro", "AA:BB:CC:11:22:33", null))
        assertFalse(coordinator.matchesTarget("Redmi Watch", "AA:BB:CC:11:22:33", null))
        assertFalse(coordinator.matchesTarget(null, "AA:BB:CC:11:22:33", null))
    }

    @Test
    fun explicitSelectedTargetOverridesDefaultNameMatching() {
        val coordinator = PopupCoordinator()
        val chosenAddress = "11:22:33:44:55:66"

        assertTrue(coordinator.matchesTarget("Other Earbuds", chosenAddress, chosenAddress))
        assertTrue(coordinator.matchesTarget("Other Earbuds", chosenAddress.lowercase(), chosenAddress))
        assertFalse(coordinator.matchesTarget("Monster Airmars XKT26", "AA:BB:CC:DD:EE:FF", chosenAddress))
    }

    @Test
    fun normalizesBatteryReadingRange() {
        val coordinator = PopupCoordinator()

        assertEquals(0, coordinator.normalizeBatteryLevel(0))
        assertEquals(85, coordinator.normalizeBatteryLevel(85))
        assertEquals(100, coordinator.normalizeBatteryLevel(100))
        assertNull(coordinator.normalizeBatteryLevel(-1))
        assertNull(coordinator.normalizeBatteryLevel(101))
        assertNull(coordinator.normalizeBatteryLevel(-100))
    }

    @Test
    fun enforcesCooldownWindowAndAllowsAfterExpiry() {
        var now = 1_000L
        val coordinator = PopupCoordinator(clockMillis = { now })
        val settings = AppSettings(cooldownSeconds = 10)

        val first = coordinator.evaluateConnectionTrigger(
            deviceName = "Monster Airmars XKT26",
            deviceAddress = "AA:BB:CC:00:00:01",
            settings = settings,
            isScreenUnlocked = true,
            hasOverlayPermission = true
        )
        assertEquals(PopupDecision.Show, first)

        now = 5_000L
        val duringCooldown = coordinator.evaluateConnectionTrigger(
            deviceName = "Monster Airmars XKT26",
            deviceAddress = "AA:BB:CC:00:00:01",
            settings = settings,
            isScreenUnlocked = true,
            hasOverlayPermission = true
        )
        assertEquals(PopupDecision.Skip(SkipReason.IN_COOLDOWN), duringCooldown)

        now = 11_000L
        val afterCooldown = coordinator.evaluateConnectionTrigger(
            deviceName = "Monster Airmars XKT26",
            deviceAddress = "AA:BB:CC:00:00:01",
            settings = settings,
            isScreenUnlocked = true,
            hasOverlayPermission = true
        )
        assertEquals(PopupDecision.Show, afterCooldown)
    }

    @Test
    fun blocksTriggerWhenDisabledLockedOrMissingOverlayPermission() {
        val coordinator = PopupCoordinator()

        assertEquals(
            PopupDecision.Skip(SkipReason.POPUP_DISABLED),
            coordinator.evaluateConnectionTrigger(
                deviceName = "XKT26",
                deviceAddress = "AA:BB:CC:00:00:01",
                settings = AppSettings(popupEnabled = false),
                isScreenUnlocked = true,
                hasOverlayPermission = true
            )
        )
        assertEquals(
            PopupDecision.Skip(SkipReason.NOT_TARGET_DEVICE),
            coordinator.evaluateConnectionTrigger(
                deviceName = "Speaker",
                deviceAddress = "AA:BB:CC:00:00:02",
                settings = AppSettings(),
                isScreenUnlocked = true,
                hasOverlayPermission = true
            )
        )
        assertEquals(
            PopupDecision.Skip(SkipReason.SCREEN_LOCKED),
            coordinator.evaluateConnectionTrigger(
                deviceName = "XKT26",
                deviceAddress = "AA:BB:CC:00:00:01",
                settings = AppSettings(),
                isScreenUnlocked = false,
                hasOverlayPermission = true
            )
        )
        assertEquals(
            PopupDecision.Skip(SkipReason.OVERLAY_PERMISSION_MISSING),
            coordinator.evaluateConnectionTrigger(
                deviceName = "XKT26",
                deviceAddress = "AA:BB:CC:00:00:01",
                settings = AppSettings(),
                isScreenUnlocked = true,
                hasOverlayPermission = false
            )
        )
    }

    @Test
    fun triggersLowBatteryAlertOncePerSessionAtOrBelowThreshold() {
        val coordinator = PopupCoordinator()

        assertFalse(coordinator.shouldTriggerLowBatteryAlert(null, 20, enabled = true, alreadyAlertedThisSession = false))
        assertFalse(coordinator.shouldTriggerLowBatteryAlert(30, 20, enabled = true, alreadyAlertedThisSession = false))
        assertFalse(coordinator.shouldTriggerLowBatteryAlert(15, 20, enabled = false, alreadyAlertedThisSession = false))
        assertFalse(coordinator.shouldTriggerLowBatteryAlert(15, 20, enabled = true, alreadyAlertedThisSession = true))
        assertTrue(coordinator.shouldTriggerLowBatteryAlert(20, 20, enabled = true, alreadyAlertedThisSession = false))
        assertTrue(coordinator.shouldTriggerLowBatteryAlert(10, 20, enabled = true, alreadyAlertedThisSession = false))
    }
}
