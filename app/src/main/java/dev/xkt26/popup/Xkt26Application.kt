package dev.xkt26.popup

import android.app.Application
import dev.xkt26.popup.data.SettingsStore
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.domain.PopupCoordinator
import dev.xkt26.popup.system.AmbientAudioPlayer
import dev.xkt26.popup.system.AudioEffectsController
import dev.xkt26.popup.system.BluetoothMonitor
import dev.xkt26.popup.system.FindTonePlayer
import dev.xkt26.popup.system.PopupOverlayController
import dev.xkt26.popup.system.Xkt26WidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Xkt26Application : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var coordinator: PopupCoordinator
        private set
    lateinit var bluetoothMonitor: BluetoothMonitor
        private set
    lateinit var overlayController: PopupOverlayController
        private set
    lateinit var audioEffectsController: AudioEffectsController
        private set
    lateinit var findTonePlayer: FindTonePlayer
        private set
    lateinit var ambientAudioPlayer: AmbientAudioPlayer
        private set

    private val _liveState = MutableStateFlow(LiveTargetState())
    val liveState: StateFlow<LiveTargetState> = _liveState.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        coordinator = PopupCoordinator()
        bluetoothMonitor = BluetoothMonitor(this, coordinator)
        overlayController = PopupOverlayController(this)
        audioEffectsController = AudioEffectsController(this)
        findTonePlayer = FindTonePlayer()
        ambientAudioPlayer = AmbientAudioPlayer(this)
        audioEffectsController.applyPreset(settingsStore.settings.value.soundPreset)
    }

    fun updateLiveState(state: LiveTargetState) {
        _liveState.value = state
        runCatching {
            Xkt26WidgetProvider.refreshAll(this, settingsStore.settings.value.customTitle, state)
        }
    }
}
