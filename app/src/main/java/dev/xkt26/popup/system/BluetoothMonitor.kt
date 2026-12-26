package dev.xkt26.popup.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import dev.xkt26.popup.domain.AppSettings
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.domain.PairedTarget
import dev.xkt26.popup.domain.PopupCoordinator

class BluetoothMonitor(
    private val context: Context,
    private val coordinator: PopupCoordinator
) {
    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun isBluetoothEnabled(): Boolean = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun getBondedTargets(): List<PairedTarget> {
        if (!PermissionHelper.checkStatus(context).bluetoothConnectGranted) return emptyList()
        val bonded = runCatching { adapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        return bonded
            .map { device ->
                PairedTarget(
                    address = device.address,
                    name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { device.address }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    @SuppressLint("MissingPermission")
    fun findConnectedTargetState(settings: AppSettings): LiveTargetState {
        if (!isBluetoothEnabled()) {
            return LiveTargetState(connected = false)
        }
        if (!PermissionHelper.checkStatus(context).bluetoothConnectGranted) {
            return LiveTargetState(connected = false)
        }
        val bonded = runCatching { adapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        val matched = bonded.firstOrNull { device ->
            val name = runCatching { device.name }.getOrNull()
            coordinator.matchesTarget(name, device.address, settings.selectedTargetAddress)
        } ?: return LiveTargetState(connected = false)

        val connected = isDeviceConnected(matched)
        val battery = if (connected) readBatteryLevel(matched) else null
        return LiveTargetState(
            connected = connected,
            deviceName = runCatching { matched.name }.getOrNull(),
            deviceAddress = matched.address,
            batteryPercent = battery
        )
    }

    fun readBatteryLevel(device: BluetoothDevice): Int? {
        val raw = runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            method.invoke(device) as? Int
        }.getOrNull() ?: return null
        return coordinator.normalizeBatteryLevel(raw)
    }

    fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = device.javaClass.getMethod("isConnected")
            method.invoke(device) as? Boolean ?: false
        }.getOrDefault(false)
    }
}
