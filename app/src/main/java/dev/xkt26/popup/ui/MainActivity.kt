package dev.xkt26.popup.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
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
import dev.xkt26.popup.system.ConnectionListenerService
import dev.xkt26.popup.system.PermissionHelper
import dev.xkt26.popup.ui.components.ConnectionPopupCard
import dev.xkt26.popup.ui.screens.ControlsGuideScreen
import dev.xkt26.popup.ui.screens.DiagnosticScanScreen
import dev.xkt26.popup.ui.screens.HomeScreen
import dev.xkt26.popup.ui.screens.LaunchableApp
import dev.xkt26.popup.ui.screens.SettingsScreen
import dev.xkt26.popup.ui.theme.Xkt26Theme
import kotlinx.coroutines.delay

private enum class AppRoute {
    HOME,
    SETTINGS,
    DIAGNOSTIC_SCAN,
    CONTROLS_GUIDE
}

class MainActivity : ComponentActivity() {

    private var permissionRefreshTick by mutableStateOf(0)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionRefreshTick++
        syncServiceWithSettings()
        refreshLiveState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as Xkt26Application
        syncServiceWithSettings()
        refreshLiveState()

        setContent {
            val settings by app.settingsStore.settings.collectAsState()
            val liveState by app.liveState.collectAsState()
            var route by remember { mutableStateOf(AppRoute.HOME) }
            var showInAppPreview by remember { mutableStateOf(false) }

            val permissions = remember(permissionRefreshTick) {
                PermissionHelper.checkStatus(this)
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
