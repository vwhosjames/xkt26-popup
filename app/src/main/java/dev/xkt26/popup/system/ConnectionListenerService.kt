package dev.xkt26.popup.system

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.xkt26.popup.R
import dev.xkt26.popup.Xkt26Application
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.domain.PopupDecision
import dev.xkt26.popup.ui.MainActivity

class ConnectionListenerService : Service() {

    private var receiverRegistered = false
    private var lowBatteryAlertSentThisSession = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingBatteryChecks = mutableListOf<Runnable>()

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            val app = application as Xkt26Application
            if (intent.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                    cancelBatteryRefreshes()
                    lowBatteryAlertSentThisSession = false
                    app.findTonePlayer.stop()
                    app.ambientAudioPlayer.stop()
                    app.updateLiveState(LiveTargetState(connected = false))
                    app.overlayController.dismiss()
                } else if (state == BluetoothAdapter.STATE_ON) {
                    app.updateLiveState(
                        app.bluetoothMonitor.findConnectedTargetState(app.settingsStore.settings.value)
                    )
                }
                return
            }

            val device = intent.bluetoothDeviceExtra() ?: return
            val deviceName = runCatching { device.name }.getOrNull()
            val settings = app.settingsStore.settings.value

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    handleTargetConnected(app, device, deviceName)
                }

                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                    if (state == BluetoothProfile.STATE_CONNECTED) {
                        handleTargetConnected(app, device, deviceName)
                    } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                        handleTargetDisconnected(app, device, deviceName)
                    }
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    handleTargetDisconnected(app, device, deviceName)
                }

                ACTION_BATTERY_LEVEL_CHANGED -> {
                    if (app.coordinator.matchesTarget(
                            deviceName,
                            device.address,
                            settings.selectedTargetAddress
                        )
                    ) {
                        val rawLevel = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                        val normalized = app.coordinator.normalizeBatteryLevel(rawLevel)
                            ?: app.bluetoothMonitor.readBatteryLevel(device)
                        app.updateLiveState(
                            LiveTargetState(
                                connected = true,
                                deviceName = deviceName,
                                deviceAddress = device.address,
                                batteryPercent = normalized
                            )
                        )
                        app.overlayController.updateBattery(normalized)
                        maybeNotifyLowBattery(app, normalized)
                    }
                }
            }
        }
    }

    private fun handleTargetConnected(
        app: Xkt26Application,
        device: BluetoothDevice,
        deviceName: String?
    ) {
        val settings = app.settingsStore.settings.value
        val battery = app.bluetoothMonitor.readBatteryLevel(device)

        if (app.coordinator.matchesTarget(deviceName, device.address, settings.selectedTargetAddress)) {
            val isFreshSession = !app.liveState.value.connected
            app.updateLiveState(
                LiveTargetState(
                    connected = true,
                    deviceName = deviceName,
                    deviceAddress = device.address,
                    batteryPercent = battery
                )
            )
            if (isFreshSession) {
                lowBatteryAlertSentThisSession = false
                app.settingsStore.update { it.copy(lastConnectedAtMillis = System.currentTimeMillis()) }
                runConnectAutomations(app)
            }
            maybeNotifyLowBattery(app, battery)
            scheduleBatteryRefreshes(app, device, deviceName)
        }

        val decision = app.coordinator.evaluateConnectionTrigger(
            deviceName = deviceName,
            deviceAddress = device.address,
            settings = settings,
            isScreenUnlocked = app.overlayController.isScreenUnlocked(),
            hasOverlayPermission = app.overlayController.hasOverlayPermission()
        )
        if (decision is PopupDecision.Show) {
            app.overlayController.show(
                title = settings.customTitle,
                batteryPercent = battery,
                themeMode = settings.themeMode,
                autoDismissSeconds = settings.autoDismissSeconds
            )
        }
    }

    private fun handleTargetDisconnected(
        app: Xkt26Application,
        device: BluetoothDevice,
        deviceName: String?
    ) {
        val settings = app.settingsStore.settings.value
        if (app.coordinator.matchesTarget(deviceName, device.address, settings.selectedTargetAddress)) {
            cancelBatteryRefreshes()
            lowBatteryAlertSentThisSession = false
            app.findTonePlayer.stop()
            app.ambientAudioPlayer.stop()
            if (settings.safeVolumeOnDisconnect) {
                val maxVol = app.audioEffectsController.getMaxMediaVolume()
                val safeVol = (maxVol * 0.15f).toInt().coerceAtLeast(0)
                if (app.audioEffectsController.getMediaVolume() > safeVol) {
                    app.audioEffectsController.setMediaVolume(safeVol)
                }
            }
            app.updateLiveState(LiveTargetState(connected = false))
            app.overlayController.dismiss()
        }
    }

    private fun runConnectAutomations(app: Xkt26Application) {
        val settings = app.settingsStore.settings.value
        app.audioEffectsController.applyPreset(settings.soundPreset)
        if (settings.restoreVolumeOnConnect) {
            val maxVol = app.audioEffectsController.getMaxMediaVolume()
            val targetVol = (maxVol * settings.preferredConnectVolumePercent / 100f).toInt()
            app.audioEffectsController.setMediaVolume(targetVol)
        }
        if (settings.autoPlayOnConnect) {
            mainHandler.postDelayed({
                app.audioEffectsController.sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            }, 600L)
        }
        val pkg = settings.autoOpenPackage
        if (!pkg.isNullOrBlank()) {
            mainHandler.postDelayed({
                runCatching {
                    val launch = packageManager.getLaunchIntentForPackage(pkg)
                        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (launch != null) startActivity(launch)
                }
            }, 400L)
        }
    }

    private fun maybeNotifyLowBattery(app: Xkt26Application, batteryPercent: Int?) {
        val settings = app.settingsStore.settings.value
        val shouldAlert = app.coordinator.shouldTriggerLowBatteryAlert(
            batteryPercent = batteryPercent,
            thresholdPercent = settings.lowBatteryThreshold,
            enabled = settings.lowBatteryAlertEnabled,
            alreadyAlertedThisSession = lowBatteryAlertSentThisSession
        )
        if (!shouldAlert || batteryPercent == null) return
        if (!PermissionHelper.checkStatus(this).notificationsGranted) return

        lowBatteryAlertSentThisSession = true
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("${settings.customTitle} battery low ($batteryPercent%)")
            .setContentText("Place earbuds in the charging case soon.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()
        manager.notify(LOW_BATTERY_NOTIFICATION_ID, notification)
    }

    private fun scheduleBatteryRefreshes(
        app: Xkt26Application,
        device: BluetoothDevice,
        deviceName: String?
    ) {
        cancelBatteryRefreshes()
        // Android HFP often exposes a cached last-known battery level (e.g. 90%) right on connect
        // before the earbuds report their fresh reading (e.g. 80%). Re-check briefly after connect.
        val delaysMs = longArrayOf(800L, 1800L, 3500L)
        for (delay in delaysMs) {
            val task = Runnable {
                if (!app.bluetoothMonitor.isDeviceConnected(device)) return@Runnable
                val freshBattery = app.bluetoothMonitor.readBatteryLevel(device) ?: return@Runnable
                app.updateLiveState(
                    LiveTargetState(
                        connected = true,
                        deviceName = deviceName,
                        deviceAddress = device.address,
                        batteryPercent = freshBattery
                    )
                )
                app.overlayController.updateBattery(freshBattery)
                maybeNotifyLowBattery(app, freshBattery)
            }
            pendingBatteryChecks.add(task)
            mainHandler.postDelayed(task, delay)
        }
    }

    private fun cancelBatteryRefreshes() {
        for (task in pendingBatteryChecks) {
            mainHandler.removeCallbacks(task)
        }
        pendingBatteryChecks.clear()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundSafe()
        registerBluetoothReceiver()

        val app = application as Xkt26Application
        app.updateLiveState(
            app.bluetoothMonitor.findConnectedTargetState(app.settingsStore.settings.value)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        cancelBatteryRefreshes()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(bluetoothReceiver) }
            receiverRegistered = false
        }
        (application as Xkt26Application).overlayController.dismiss()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafe() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            }.onFailure {
                stopSelf()
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            bluetoothReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Low Battery Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies once when earbuds reach the low-battery threshold"
        }
        manager.createNotificationChannel(alertChannel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_listening_title))
            .setContentText(getString(R.string.notification_listening_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    @Suppress("DEPRECATION")
    private fun Intent.bluetoothDeviceExtra(): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        private const val CHANNEL_ID = "xkt26_connection_listener"
        private const val ALERT_CHANNEL_ID = "xkt26_low_battery_alert"
        private const val NOTIFICATION_ID = 1026
        private const val LOW_BATTERY_NOTIFICATION_ID = 1027
        const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"

        fun start(context: Context) {
            if (!PermissionHelper.checkStatus(context).bluetoothConnectGranted) return
            val intent = Intent(context, ConnectionListenerService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ConnectionListenerService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
