package com.spacecuriosity.app.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.CrewRepository
import com.spacecuriosity.app.data.CrewSummary
import com.spacecuriosity.app.data.StationRepository
import com.spacecuriosity.app.data.StationStatus
import com.spacecuriosity.app.ui.latestArrival
import com.spacecuriosity.app.ui.stationCrewCount
import com.spacecuriosity.app.ui.stationSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * The space station widgets. They update every three hours, as often as the site's crew feed does, from the same
 * two AWS files the app reads. Without a connection they show the copy saved on the phone.
 */
abstract class StationWidget : AppWidgetProvider() {
    protected class Data(val stations: Map<String, StationStatus>?, val crew: CrewSummary?)

    /** The app page a tap opens, one of [PAGES]. */
    protected abstract val page: String
    protected abstract fun views(context: Context, data: Data): RemoteViews

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val stations = async { StationRepository.latest().getOrNull() ?: StationRepository.saved() }
                val crew = async { CrewRepository.latest().getOrNull() ?: CrewRepository.saved() }
                val views = views(context, Data(stations.await(), crew.await()))
                appWidgetIds.forEach { id ->
                    views.setOnClickPendingIntent(R.id.widget_root, open(context, id))
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun open(context: Context, id: Int): PendingIntent = PendingIntent.getActivity(
        context,
        id,
        Intent(context, MainActivity::class.java).putExtra(EXTRA_PAGE, page).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        const val EXTRA_PAGE = "widget_page"

        /** The only pages a widget may open. */
        val PAGES = setOf("crew", "station3d\tiss\t", "station3d\ttiangong\t")
    }
}

/** Everyone in space, and what is at each station. */
class PeopleInSpaceWidgetProvider : StationWidget() {
    override val page = "crew"

    override fun views(context: Context, data: Data) = RemoteViews(context.packageName, R.layout.widget_people_in_space).apply {
        setTextViewText(R.id.widget_count, data.crew?.count?.toString() ?: "–")
        setTextViewText(R.id.widget_iss, line("ISS", "iss", data))
        setTextViewText(R.id.widget_tiangong, line("Tiangong", "tiangong", data))
    }

    private fun line(name: String, key: String, data: Data): String {
        val status = data.stations?.get(key)
        val summary = stationSummary(stationCrewCount(key, status, data.crew), status, System.currentTimeMillis())
        return if (summary.isEmpty()) name else "$name: $summary"
    }
}

/** One station: its crew, docked ships and latest arrival. */
abstract class OneStationWidget(private val key: String, private val name: String, private val picture: Int) : StationWidget() {
    override val page = "station3d\t$key\t"

    override fun views(context: Context, data: Data) = RemoteViews(context.packageName, R.layout.widget_station).apply {
        val status = data.stations?.get(key)
        val now = System.currentTimeMillis()
        setImageViewResource(R.id.widget_picture, picture)
        setTextViewText(R.id.widget_title, name)
        setTextViewText(
            R.id.widget_summary,
            stationSummary(stationCrewCount(key, status, data.crew), status, now).ifEmpty { "Open the app to check again" }
        )
        setTextViewText(R.id.widget_latest, latestArrival(status, now, ZoneId.systemDefault()).orEmpty())
    }
}

class IssWidgetProvider : OneStationWidget("iss", "ISS", R.drawable.model_iss)
class TiangongWidgetProvider : OneStationWidget("tiangong", "Tiangong", R.drawable.model_tiangong)
