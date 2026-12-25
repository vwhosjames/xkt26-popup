package dev.xkt26.popup.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.xkt26.popup.R
import dev.xkt26.popup.Xkt26Application
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.ui.MainActivity

class Xkt26WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? Xkt26Application
        val liveState = app?.liveState?.value ?: LiveTargetState()
        val title = app?.settingsStore?.settings?.value?.customTitle ?: context.getString(R.string.default_popup_title)
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, title, liveState)
        }
    }

    companion object {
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
