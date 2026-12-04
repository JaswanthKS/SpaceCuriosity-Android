package com.spacecuriosity.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.LaunchRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class NextLaunchWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val result = LaunchRepository.latest(forceRefresh = true)
            withContext(Dispatchers.Main) {
                val manager = AppWidgetManager.getInstance(context)
                appWidgetIds.forEach { id ->
                    updateWidget(context, manager, id, result.getOrNull()?.launches?.firstOrNull {
                        it.launchAtMillis > System.currentTimeMillis()
                    }?.let { it.title to it.launchAtMillis })
                }
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: intArrayOf()
            if (ids.isNotEmpty()) onUpdate(context, AppWidgetManager.getInstance(context), ids)
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int, next: Pair<String, Long>?) {
        val views = RemoteViews(context.packageName, R.layout.widget_next_launch)
        val (title, launchAt) = next ?: ("" to 0L)
        views.setTextViewText(R.id.widget_title, title.ifBlank { "No upcoming launch found" })
        views.setTextViewText(
            R.id.widget_time,
            if (launchAt > 0L) DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a")
                .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(launchAt))
            else "Open the app to check again"
        )
        val intent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, intent)
        manager.updateAppWidget(id, views)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NextLaunchWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val intent = Intent(context, NextLaunchWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
