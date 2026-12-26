package dev.xkt26.popup.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.xkt26.popup.R
import dev.xkt26.popup.Xkt26Application
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.ui.MainActivity

class Xkt26WidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action in REFRESH_ACTIONS) {
            val app = context.applicationContext as? Xkt26Application ?: return
            val freshState = if (action == BluetoothAdapter.ACTION_STATE_CHANGED &&
                intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR) != BluetoothAdapter.STATE_ON
            ) {
                LiveTargetState(connected = false)
            } else {
                app.bluetoothMonitor.findConnectedTargetState(app.settingsStore.settings.value)
            }
            app.updateLiveState(freshState)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? Xkt26Application
        val settings = app?.settingsStore?.settings?.value
        // Always query real Bluetooth state instead of trusting stale cached state
        val liveState = if (app != null && settings != null) {
            app.bluetoothMonitor.findConnectedTargetState(settings).also {
                app.updateLiveState(it)
            }
        } else {
            LiveTargetState()
        }
        val title = settings?.customTitle ?: context.getString(R.string.default_popup_title)
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, title, liveState)
        }
    }

    companion object {
        private val REFRESH_ACTIONS = setOf(
            BluetoothAdapter.ACTION_STATE_CHANGED,
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            ConnectionListenerService.ACTION_BATTERY_LEVEL_CHANGED
        )

        fun refreshAll(context: Context, title: String, liveState: LiveTargetState) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, Xkt26WidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id, title, liveState)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            title: String,
            liveState: LiveTargetState
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_xkt26)
            views.setTextViewText(R.id.widget_title, title.ifBlank { "XKT26" })
            views.setTextViewText(
                R.id.widget_status,
                if (liveState.connected) "Connected" else "Disconnected"
            )
            views.setTextViewText(
                R.id.widget_battery,
                liveState.batteryPercent?.let { "$it%" } ?: "—"
            )
            val progress = (liveState.batteryPercent ?: 0).coerceIn(0, 100)
            views.setProgressBar(R.id.widget_battery_bar, 100, progress, false)

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
