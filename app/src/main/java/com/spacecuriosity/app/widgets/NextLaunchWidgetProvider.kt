package com.spacecuriosity.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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

}
