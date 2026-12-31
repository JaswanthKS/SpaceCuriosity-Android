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
import com.spacecuriosity.app.data.UpcomingLaunch
import com.spacecuriosity.app.ui.nextDated
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
                    updateWidget(context, manager, id, result.getOrNull()?.launches?.let { launches ->
                        nextDated(launches, System.currentTimeMillis())
                    })
                }
                pending.finish()
            }
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int, next: UpcomingLaunch?) {
        val views = RemoteViews(context.packageName, R.layout.widget_next_launch)
        views.setTextViewText(R.id.widget_title, next?.title ?: "No upcoming launch found")
        views.setTextViewText(
            R.id.widget_time,
            when {
                next == null -> "Open the app to check again"
                // A day without a time is a UTC day, so the phone's time zone must not move it.
                !next.precise -> DateTimeFormatter.ofPattern("EEE, MMM d").withZone(ZoneOffset.UTC)
                    .format(Instant.ofEpochMilli(next.launchAtMillis)) + " · time not confirmed"
                else -> DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a")
                    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(next.launchAtMillis))
            }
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
