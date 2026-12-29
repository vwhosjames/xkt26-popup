package dev.xkt26.popup.system

import android.app.KeyguardManager
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.xkt26.popup.domain.ThemeMode
import dev.xkt26.popup.ui.components.ConnectionPopupCard
import dev.xkt26.popup.ui.theme.Xkt26Theme
import kotlinx.coroutines.delay

class PopupOverlayController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var overlayVisible by mutableStateOf(false)
    private var currentTitle by mutableStateOf("")
    private var currentBattery by mutableStateOf<Int?>(null)
    private var currentThemeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var dismissRunnable: Runnable? = null
    private var removeViewRunnable: Runnable? = null

    fun isScreenUnlocked(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return keyguard?.isKeyguardLocked == false
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    fun show(
        title: String,
        batteryPercent: Int?,
        themeMode: ThemeMode,
        autoDismissSeconds: Int
    ): Boolean {
        if (!hasOverlayPermission() || !isScreenUnlocked()) return false

        mainHandler.post {
            // Cancel any pending removal if re-triggered mid-exit (interruptible)
            removeViewRunnable?.let { mainHandler.removeCallbacks(it) }
            removeViewRunnable = null

            currentTitle = title
            currentBattery = batteryPercent
            currentThemeMode = themeMode

            if (overlayView == null) {
                overlayVisible = false
                attachOverlay(autoDismissSeconds)
            } else {
                overlayVisible = true
                scheduleAutoDismiss(autoDismissSeconds)
            }
        }
        return true
    }

    fun updateBattery(batteryPercent: Int?) {
        mainHandler.post {
            currentBattery = batteryPercent
        }
    }

    fun dismiss() {
        mainHandler.post {
            dismissRunnable?.let { mainHandler.removeCallbacks(it) }
            dismissRunnable = null
            if (overlayView == null) return@post

            // Trigger symmetric exit animation (180ms) before detaching WindowManager view
            overlayVisible = false
            removeViewRunnable?.let { mainHandler.removeCallbacks(it) }
            val teardown = Runnable {
                overlayView?.let { view ->
                    runCatching { windowManager.removeView(view) }
                }
                overlayLifecycleOwner?.destroy()
                overlayView = null
                overlayLifecycleOwner = null
                removeViewRunnable = null
            }
            removeViewRunnable = teardown
            mainHandler.postDelayed(teardown, 200L)
        }
    }

    private fun attachOverlay(autoDismissSeconds: Int) {
        val owner = OverlayLifecycleOwner().apply { create() }
        overlayLifecycleOwner = owner

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                LaunchedEffect(Unit) {
                    delay(16)
                    overlayVisible = true
                }

                Xkt26Theme(themeMode = currentThemeMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { dismiss() },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        ConnectionPopupCard(
                            title = currentTitle,
                            batteryPercent = currentBattery,
                            visible = overlayVisible,
                            onDismiss = { dismiss() },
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

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }

        val added = runCatching { windowManager.addView(composeView, params) }.isSuccess
        if (added) {
            overlayView = composeView
            scheduleAutoDismiss(autoDismissSeconds)
        } else {
            owner.destroy()
            overlayLifecycleOwner = null
        }
    }

    private fun scheduleAutoDismiss(autoDismissSeconds: Int) {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable { dismiss() }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, autoDismissSeconds.coerceIn(2, 15) * 1000L)
    }

    private class OverlayLifecycleOwner :
        SavedStateRegistryOwner,
        ViewModelStoreOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateRegistryController.savedStateRegistry

        override val viewModelStore: ViewModelStore
            get() = store

        fun create() {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}
