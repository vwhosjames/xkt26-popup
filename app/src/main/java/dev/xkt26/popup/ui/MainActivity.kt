package dev.xkt26.popup.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.xkt26.popup.Xkt26Application
import dev.xkt26.popup.domain.AmbientTrack
import dev.xkt26.popup.system.BluetoothTimerReceiver
import dev.xkt26.popup.system.ConnectionListenerService
import dev.xkt26.popup.system.PermissionHelper
import dev.xkt26.popup.system.ShizukuBluetoothController
import dev.xkt26.popup.system.ShizukuStatus
import dev.xkt26.popup.ui.components.ConnectionPopupCard
import dev.xkt26.popup.ui.screens.AmbientScreen
import dev.xkt26.popup.ui.screens.ControlsGuideScreen
import dev.xkt26.popup.ui.screens.DiagnosticScanScreen
import dev.xkt26.popup.ui.screens.HomeScreen
import dev.xkt26.popup.ui.screens.LaunchableApp
import dev.xkt26.popup.ui.screens.SettingsScreen
import dev.xkt26.popup.ui.theme.Xkt26Theme
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku
import java.util.Calendar

private enum class AppRoute {
    HOME,
    SETTINGS,
    DIAGNOSTIC_SCAN,
    CONTROLS_GUIDE,
    AMBIENT
}

class MainActivity : ComponentActivity() {

    private var permissionRefreshTick by mutableStateOf(0)

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuBluetoothController.PERMISSION_REQUEST_CODE) {
                permissionRefreshTick++
                val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku permission granted"
                } else {
                    "Shizuku permission denied"
                }
                runOnUiThread {
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }

    private val ambientPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val displayName = resolveDisplayName(uri)
        val app = application as Xkt26Application
        val uriString = uri.toString()
        app.settingsStore.update { current ->
            val updated = (current.ambientTracks.filterNot { it.uri == uriString } +
                AmbientTrack(uri = uriString, name = displayName))
            current.copy(ambientTracks = updated, selectedAmbientUri = uriString)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionRefreshTick++
        syncServiceWithSettings()
        refreshLiveState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuPermissionListener) }
        val app = application as Xkt26Application
        syncServiceWithSettings()
        refreshLiveState()

        setContent {
            val settings by app.settingsStore.settings.collectAsState()
            val liveState by app.liveState.collectAsState()
            val isAmbientPlaying by app.ambientAudioPlayer.isPlaying.collectAsState()
            val ambientPlayingUri by app.ambientAudioPlayer.currentUri.collectAsState()
            val ambientError by app.ambientAudioPlayer.lastError.collectAsState()
            var route by remember { mutableStateOf(AppRoute.HOME) }
            var showInAppPreview by remember { mutableStateOf(false) }

            val permissions = remember(permissionRefreshTick) {
                PermissionHelper.checkStatus(this)
            }
            val shizukuStatus = remember(permissionRefreshTick, route) {
                ShizukuBluetoothController.getStatus(this)
            }
            val bondedTargets = remember(permissionRefreshTick, route) {
                app.bluetoothMonitor.getBondedTargets()
            }
            var mediaVolume by remember(permissionRefreshTick) {
                mutableStateOf(app.audioEffectsController.getMediaVolume())
            }
            val maxMediaVolume = remember {
                app.audioEffectsController.getMaxMediaVolume()
            }
            var isPlaying by remember {
                mutableStateOf(app.audioEffectsController.isMusicPlaying())
            }
            var isFindTonePlaying by remember { mutableStateOf(app.findTonePlayer.isPlaying()) }
            var eqStatusText by remember {
                mutableStateOf(app.audioEffectsController.applyPreset(settings.soundPreset).engineLabel)
            }
            val launchableApps = remember(route) {
                if (route == AppRoute.SETTINGS) loadLaunchableApps() else emptyList()
            }

            // Real-time sync when hardware Volume Up/Down buttons are pressed
            DisposableEffect(Unit) {
                val volumeReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        mediaVolume = app.audioEffectsController.getMediaVolume()
                    }
                }
                val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
                ContextCompat.registerReceiver(
                    this@MainActivity,
                    volumeReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                onDispose {
                    runCatching { unregisterReceiver(volumeReceiver) }
                }
            }

            // Keep Play/Pause state and Volume slider synced while Home is visible
            LaunchedEffect(route) {
                if (route == AppRoute.HOME) {
                    while (true) {
                        isPlaying = app.audioEffectsController.isMusicPlaying()
                        mediaVolume = app.audioEffectsController.getMediaVolume()
                        delay(500L)
                    }
                }
            }

            LaunchedEffect(showInAppPreview, settings.autoDismissSeconds) {
                if (showInAppPreview) {
                    delay(settings.autoDismissSeconds.coerceIn(2, 15) * 1000L)
                    showInAppPreview = false
                }
            }

            Xkt26Theme(themeMode = settings.themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val enter = slideInHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                            ) { width -> if (forward) width / 5 else -width / 5 } +
                                fadeIn(animationSpec = tween(180))
                            val exit = slideOutHorizontally(
                                animationSpec = tween(190, easing = FastOutSlowInEasing)
                            ) { width -> if (forward) -width / 5 else width / 5 } +
                                fadeOut(animationSpec = tween(150))
                            enter togetherWith exit
                        },
                        label = "route_transition"
                    ) { activeRoute ->
                        when (activeRoute) {
                        AppRoute.HOME -> HomeScreen(
                            settings = settings,
                            liveState = liveState,
                            permissions = permissions,
                            mediaVolume = mediaVolume,
                            maxMediaVolume = maxMediaVolume,
                            isPlaying = isPlaying,
                            eqStatusText = eqStatusText,
                            isFindTonePlaying = isFindTonePlaying,
                            isAmbientPlaying = isAmbientPlaying,
                            shizukuStatus = shizukuStatus,
                            onVolumeChange = { level ->
                                mediaVolume = level
                                app.audioEffectsController.setMediaVolume(level)
                            },
                            onPlayPause = {
                                app.audioEffectsController.playPause()
                                isPlaying = !isPlaying
                            },
                            onPreviousTrack = { app.audioEffectsController.previousTrack() },
                            onNextTrack = { app.audioEffectsController.nextTrack() },
                            onSelectPreset = { preset ->
                                app.settingsStore.update { it.copy(soundPreset = preset) }
                                eqStatusText = app.audioEffectsController.applyPreset(preset).engineLabel
                            },
                            onOpenSystemEq = {
                                val launched = app.audioEffectsController.systemEqualizerIntents().any { intent ->
                                    runCatching { startActivity(intent) }.isSuccess
                                }
                                if (!launched) {
                                    eqStatusText = "Sound settings not available on this phone"
                                }
                            },
                            onOpenAmbient = { route = AppRoute.AMBIENT },
                            onOpenMultiAudio = {
                                val launched = app.audioEffectsController.multiAudioIntents().any { intent ->
                                    runCatching { startActivity(intent) }.isSuccess
                                }
                                if (!launched) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Sound Assistant not available on this phone",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onSetBtTimerMinutes = { minutes ->
                                val triggerAt = System.currentTimeMillis() + minutes * 60_000L
                                BluetoothTimerReceiver.schedule(this@MainActivity, triggerAt)
                                app.settingsStore.update { it.copy(btTimerTriggerAtMillis = triggerAt) }
                                Toast.makeText(
                                    this@MainActivity,
                                    "Bluetooth timer set for ${minutes}m",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onPickBtTimerTime = { openBtTimerPicker() },
                            onCancelBtTimer = {
                                BluetoothTimerReceiver.cancel(this@MainActivity)
                                app.settingsStore.update { it.copy(btTimerTriggerAtMillis = null) }
                            },
                            onSetupShizuku = {
                                when (ShizukuBluetoothController.getStatus(this@MainActivity)) {
                                    ShizukuStatus.NEEDS_PERMISSION -> ShizukuBluetoothController.requestPermission()
                                    ShizukuStatus.NOT_INSTALLED, ShizukuStatus.NOT_RUNNING -> {
                                        runCatching {
                                            startActivity(ShizukuBluetoothController.openShizukuOrStoreIntent(this@MainActivity))
                                        }
                                    }
                                    ShizukuStatus.READY -> permissionRefreshTick++
                                }
                            },
                            onToggleFindTone = {
                                if (app.findTonePlayer.isPlaying()) {
                                    app.findTonePlayer.stop()
                                    isFindTonePlaying = false
                                } else {
                                    isFindTonePlaying = true
                                    app.findTonePlayer.start {
                                        runOnUiThread { isFindTonePlaying = false }
                                    }
                                }
                            },
                            onOpenControlsGuide = { route = AppRoute.CONTROLS_GUIDE },
                            onTestPopup = {
                                val shownAsOverlay = app.overlayController.show(
                                    title = settings.customTitle,
                                    batteryPercent = liveState.batteryPercent ?: 98,
                                    themeMode = settings.themeMode,
                                    autoDismissSeconds = settings.autoDismissSeconds
                                )
                                if (!shownAsOverlay) {
                                    showInAppPreview = true
                                }
                            },
                            onOpenSettings = { route = AppRoute.SETTINGS },
                            onRequestBluetooth = { requestBluetoothPermissions() },
                            onRequestOverlay = {
                                runCatching { startActivity(PermissionHelper.overlaySettingsIntent(this@MainActivity)) }
                            },
                            onRequestNotifications = { requestNotificationPermission() },
                            onRequestBatteryOptimization = {
                                runCatching {
                                    startActivity(PermissionHelper.batteryOptimizationIntent(this@MainActivity))
                                }.onFailure {
                                    startActivity(PermissionHelper.appDetailsIntent(this@MainActivity))
                                }
                            }
                        )

                        AppRoute.SETTINGS -> SettingsScreen(
                            settings = settings,
                            bondedTargets = bondedTargets,
                            launchableApps = launchableApps,
                            onBack = { route = AppRoute.HOME },
                            onUpdateSettings = { transform ->
                                app.settingsStore.update(transform)
                                refreshLiveState()
                            },
                            onToggleListener = { enabled ->
                                app.settingsStore.update { it.copy(listenerEnabled = enabled) }
                                if (enabled) {
                                    ConnectionListenerService.start(this@MainActivity)
                                } else {
                                    ConnectionListenerService.stop(this@MainActivity)
                                }
                            },
                            onOpenDiagnosticScan = { route = AppRoute.DIAGNOSTIC_SCAN }
                        )

                        AppRoute.DIAGNOSTIC_SCAN -> DiagnosticScanScreen(
                            onBack = { route = AppRoute.SETTINGS },
                            onRequestScanPermission = { requestBluetoothPermissions() }
                        )

                        AppRoute.CONTROLS_GUIDE -> ControlsGuideScreen(
                            onBack = { route = AppRoute.HOME }
                        )

                        AppRoute.AMBIENT -> AmbientScreen(
                            settings = settings,
                            isPlaying = isAmbientPlaying,
                            playingUri = ambientPlayingUri,
                            errorMessage = ambientError,
                            onBack = { route = AppRoute.HOME },
                            onAddAudio = {
                                ambientPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onPlayTrack = { track ->
                                app.settingsStore.update { it.copy(selectedAmbientUri = track.uri) }
                                app.ambientAudioPlayer.play(
                                    uriString = track.uri,
                                    volumePercent = settings.ambientVolumePercent,
                                    loop = settings.ambientLoop
                                )
                            },
                            onStop = { app.ambientAudioPlayer.stop() },
                            onRemoveTrack = { track ->
                                if (ambientPlayingUri == track.uri) {
                                    app.ambientAudioPlayer.stop()
                                }
                                app.settingsStore.update { current ->
                                    current.copy(
                                        ambientTracks = current.ambientTracks.filterNot { it.uri == track.uri },
                                        selectedAmbientUri = current.selectedAmbientUri.takeIf { it != track.uri }
                                    )
                                }
                            },
                            onVolumeChange = { vol ->
                                app.settingsStore.update { it.copy(ambientVolumePercent = vol) }
                                app.ambientAudioPlayer.setVolume(vol)
                            },
                            onToggleLoop = { loop ->
                                app.settingsStore.update { it.copy(ambientLoop = loop) }
                                app.ambientAudioPlayer.setLooping(loop)
                            }
                        )
                        }
                    }

                    // Fallback in-app preview when overlay permission is not yet granted
                    if (showInAppPreview) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { showInAppPreview = false },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            ConnectionPopupCard(
                                title = settings.customTitle,
                                batteryPercent = liveState.batteryPercent ?: 98,
                                visible = true,
                                onDismiss = { showInAppPreview = false },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 18.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {}
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefreshTick++
        syncServiceWithSettings()
        refreshLiveState()
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener) }
        super.onDestroy()
    }

    private fun openBtTimerPicker() {
        val cal = Calendar.getInstance()
        val dialog = TimePickerDialog(
            this,
            { _, hour, minute ->
                val target = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                val app = application as Xkt26Application
                BluetoothTimerReceiver.schedule(this, target.timeInMillis)
                app.settingsStore.update { it.copy(btTimerTriggerAtMillis = target.timeInMillis) }
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            false
        )
        dialog.show()
    }

    private fun resolveDisplayName(uri: Uri): String {
        val queried = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return queried?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Ambient Track"
    }

    private fun requestBluetoothPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        permissionLauncher.launch(perms)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        } else {
            runCatching { startActivity(PermissionHelper.appNotificationSettingsIntent(this)) }
        }
    }

    private fun syncServiceWithSettings() {
        val app = application as Xkt26Application
        if (app.settingsStore.settings.value.listenerEnabled) {
            ConnectionListenerService.start(this)
        } else {
            ConnectionListenerService.stop(this)
        }
    }

    private fun refreshLiveState() {
        val app = application as Xkt26Application
        app.updateLiveState(
            app.bluetoothMonitor.findConnectedTargetState(app.settingsStore.settings.value)
        )
    }

    private fun loadLaunchableApps(): List<LaunchableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = runCatching {
            packageManager.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == packageName) return@mapNotNull null
                val label = runCatching { info.loadLabel(packageManager).toString() }
                    .getOrDefault(pkg)
                LaunchableApp(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
