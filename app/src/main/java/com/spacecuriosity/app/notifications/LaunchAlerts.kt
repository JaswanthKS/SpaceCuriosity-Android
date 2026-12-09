package com.spacecuriosity.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R
import com.spacecuriosity.app.data.IsoTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private typealias LaunchReminder = LaunchFeedRecord

private data class ParsedLaunchFeed(val raw: String, val generatedAtMillis: Long, val launches: List<LaunchReminder>)

object LaunchAlerts {
    const val ACTION_SYNC = "com.spacecuriosity.app.action.SYNC_LAUNCH_ALERTS"
    private const val ACTION_REMINDER = "com.spacecuriosity.app.action.LAUNCH_REMINDER"
    private const val ACTION_TEST = "com.spacecuriosity.app.action.TEST_LAUNCH_REMINDER"
    private const val SITE_ORIGIN = "https://www.spacecuriosity.com/"
    private const val SITE_LAUNCHES_URL = "https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json"
    private const val SCHEDULE_PAGE_URL = "https://www.spacecuriosity.com/launch-schedule/"
    private const val PREFS = "launch_alert_preferences"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_FEED = "last_feed"
    private const val KEY_SCHEDULED_IDS = "scheduled_ids"
    private const val KEY_STATUS_AT = "status_at"
    private const val KEY_STATUS_OK = "status_ok"
    private const val KEY_STATUS_TEXT = "status_text"
    private const val KEY_FEED_GENERATED_AT = "feed_generated_at"
    private const val KEY_NEXT_AT = "next_reminder_at"
    private const val KEY_NEXT_TEXT = "next_reminder_text"
    private const val CHANNEL_ID = "spacecuriosity_launch_alerts"
    private const val SYNC_REQUEST_CODE = 84521
    private const val TEST_REQUEST_CODE = 84522
    private const val TEST_NOTIFICATION_ID = 84523
    private const val SYNC_INTERVAL = 15 * 60 * 1000L
    private const val SCHEDULE_WINDOW = 92L * 24 * 60 * 60 * 1000

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun notificationsAllowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun launchAlertsChannelAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun exactAlarmsAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            createNotificationChannel(context)
            schedulePeriodicRefresh(context)
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context) }
        } else {
            cancelScheduledAlarms(context)
            cancelPeriodicRefresh(context)
            prefs(context).edit().remove(KEY_NEXT_AT).remove(KEY_NEXT_TEXT).apply()
        }
    }

    suspend fun syncFromSite(context: Context): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext)) return@withContext 0
        if (!notificationsAllowed(appContext)) {
            recordStatus(appContext, false, "Notifications are off for SpaceCuriosity in Android settings.")
            return@withContext 0
        }
        if (!launchAlertsChannelAllowed(appContext)) {
            recordStatus(appContext, false, "The Launch alerts notification category is turned off in Android settings.")
            return@withContext 0
        }

        val download = runCatching { downloadLaunchFeed() }
        val now = System.currentTimeMillis()
        val selected = freshestFeed(appContext, download.getOrNull(), now)
        if (selected == null) {
            val reason = download.exceptionOrNull()?.let { describeError(it) }
                ?: "the site's launch data could not be read"
            recordStatus(appContext, false, "Couldn't update reminders: $reason.")
            return@withContext 0
        }
        val scheduled = scheduleLaunches(appContext, selected.launches)
        prefs(appContext).edit().putLong(KEY_FEED_GENERATED_AT, selected.generatedAtMillis).apply()
        val launchCount = scheduled.first
        val reminderCount = scheduled.second
        val usingSaved = download.isFailure || download.getOrNull() != selected.raw
        val summary = when {
            launchCount == 0 -> "No launches with a confirmed time in the next 92 days."
            else -> "${plural(launchCount, "launch", "launches")}, ${plural(reminderCount, "reminder", "reminders")} set"
        } + if (usingSaved) " (from the last saved schedule)." else "."
        recordStatus(appContext, true, summary)
        launchCount
    }

    fun rescheduleFromCache(context: Context) {
        if (!isEnabled(context) || !notificationsAllowed(context) || !launchAlertsChannelAllowed(context)) return
        val feed = prefs(context).getString(KEY_LAST_FEED, null) ?: return
        runCatching { parseLaunchFeed(feed) }.onSuccess { scheduleLaunches(context, it.launches) }
    }

    fun refresh(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            syncFromSite(context.applicationContext)
        }
    }

    fun schedulePeriodicRefresh(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = syncPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + SYNC_INTERVAL,
            SYNC_INTERVAL,
            pendingIntent
        )
    }

    fun cancelPeriodicRefresh(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        syncPendingIntent(context, PendingIntent.FLAG_NO_CREATE)?.let(alarmManager::cancel)
    }

    /**
     * One line per fact for the Launch alerts card, so a missing alert can be traced on the
     * phone itself: when reminders were last set, what is next, and anything that blocks them.
     */
    fun statusLines(context: Context): List<String> {
        val preferences = prefs(context)
        val now = System.currentTimeMillis()
        val lines = mutableListOf<String>()
        val statusAt = preferences.getLong(KEY_STATUS_AT, 0L)
        val statusText = preferences.getString(KEY_STATUS_TEXT, null)
        if (statusAt > 0L && statusText != null) {
            lines += "Checked ${formatWhen(statusAt, now)}: $statusText"
        } else {
            lines += "Reminders haven't been set yet. Open the app with internet on."
        }
        val nextAt = preferences.getLong(KEY_NEXT_AT, 0L)
        val nextText = preferences.getString(KEY_NEXT_TEXT, null)
        if (nextAt > now && nextText != null) {
            lines += "Next: $nextText, ${formatWhen(nextAt, now)}"
        }
        val generatedAt = preferences.getLong(KEY_FEED_GENERATED_AT, 0L)
        if (generatedAt > 0L && now - generatedAt > LaunchFeedPolicy.FEED_AGE_WARNING_MILLIS) {
            val hours = (now - generatedAt) / (60 * 60 * 1000L)
            lines += "The site's launch data is ${plural(hours.toInt(), "hour", "hours")} old, so recent schedule changes may be missing."
        }
        return lines
    }

    /** Sends a test reminder through the same alarm path as real reminders, one minute from now. */
    fun scheduleTestAlert(context: Context): Long {
        createNotificationChannel(context)
        val fireAt = System.currentTimeMillis() + 60_000L
        val intent = Intent(context, LaunchAlertReceiver::class.java).apply {
            action = ACTION_TEST
            data = Uri.parse("spacecuriosity://reminder-test")
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, TEST_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarm(context, fireAt, pendingIntent)
        return fireAt
    }

    fun formatWhen(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(date)
        return when (date.toLocalDate()) {
            today -> "today $time"
            today.plusDays(1) -> "tomorrow $time"
            today.minusDays(1) -> "yesterday $time"
            else -> DateTimeFormatter.ofPattern("EEE MMM d, h:mm a", Locale.getDefault()).format(date)
        }
    }

    /** Returns (launches with reminders, reminders scheduled). */
    private fun scheduleLaunches(context: Context, launches: List<LaunchReminder>): Pair<Int, Int> {
        cancelScheduledAlarms(context)
        val now = System.currentTimeMillis()
        val ids = mutableSetOf<String>()
        var reminders = 0
        var next: Pair<Long, String>? = null
        launches.forEach { feedLaunch ->
            // Notifications only open SpaceCuriosity pages; an unexpected link falls back to
            // the schedule page instead of dropping the launch's reminders.
            val launch = if (feedLaunch.url.startsWith(SITE_ORIGIN)) feedLaunch else feedLaunch.copy(url = SCHEDULE_PAGE_URL)
            val plans = LaunchFeedPolicy.planAlarms(launch, now, SCHEDULE_WINDOW)
            plans.forEach { plan ->
                scheduleLaunchAlarm(context, launch, plan.stage)
                reminders++
                if (next == null || plan.fireAtMillis < next!!.first) {
                    next = plan.fireAtMillis to "${launch.title} (${stageName(plan.stage)} reminder)"
                }
            }
            if (plans.isNotEmpty()) ids += launch.id
        }
        prefs(context).edit().apply {
            putStringSet(KEY_SCHEDULED_IDS, ids)
            next?.let { putLong(KEY_NEXT_AT, it.first); putString(KEY_NEXT_TEXT, it.second) }
                ?: run { remove(KEY_NEXT_AT); remove(KEY_NEXT_TEXT) }
        }.apply()
        return ids.size to reminders
    }

    private fun cancelScheduledAlarms(context: Context) {
        val preferences = prefs(context)
        val ids = preferences.getStringSet(KEY_SCHEDULED_IDS, emptySet()).orEmpty().toList()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ids.forEach { id ->
            LaunchFeedPolicy.leadTimesSeconds.indices.forEach { stage ->
                launchPendingIntent(context, id, stage, PendingIntent.FLAG_NO_CREATE)?.let(alarmManager::cancel)
            }
        }
        preferences.edit().remove(KEY_SCHEDULED_IDS).apply()
    }

    private fun scheduleLaunchAlarm(context: Context, launch: LaunchReminder, stage: Int) {
        val fireAt = launch.launchAtMillis - LaunchFeedPolicy.leadTimesSeconds[stage] * 1000L
        if (fireAt <= System.currentTimeMillis()) return
        val pendingIntent = launchPendingIntent(context, launch.id, stage, PendingIntent.FLAG_UPDATE_CURRENT, launch) ?: return
        setAlarm(context, fireAt, pendingIntent)
    }

    private fun setAlarm(context: Context, fireAt: Long, pendingIntent: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || exactAlarmsAllowed(context)
        runCatching {
            when {
                exact -> alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
                else -> alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
            }
        }.onFailure {
            // Exact access can be withdrawn between the check and the call.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
        }
    }

    private fun launchPendingIntent(
        context: Context,
        id: String,
        stage: Int,
        flags: Int,
        launch: LaunchReminder? = null
    ): PendingIntent? {
        val intent = Intent(context, LaunchAlertReceiver::class.java).apply {
            action = ACTION_REMINDER
            data = Uri.parse("spacecuriosity://reminder/${Uri.encode(id)}/$stage")
            launch?.let {
                putExtra("launch_id", it.id)
                putExtra("title", it.title)
                putExtra("launch_url", it.url)
                putExtra("launch_at", it.launchAtMillis)
                putExtra("is_live", it.isLive)
                putExtra("status", it.status)
                putExtra("readiness", it.readiness)
                putExtra("precise", it.precise)
                putExtra("time_precision", it.timePrecision)
                putExtra("countdown_eligible", it.countdownEligible)
                putExtra("stage", stage)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(id, stage),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun syncPendingIntent(context: Context, flags: Int): PendingIntent? {
        val intent = Intent(context, LaunchSyncReceiver::class.java).apply {
            action = ACTION_SYNC
            data = Uri.parse("spacecuriosity://launch-alert-sync")
        }
        return PendingIntent.getBroadcast(context, SYNC_REQUEST_CODE, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun requestCode(id: String, stage: Int): Int = ("$id#$stage".hashCode() and 0x7fffffff)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun recordStatus(context: Context, ok: Boolean, text: String) {
        prefs(context).edit()
            .putLong(KEY_STATUS_AT, System.currentTimeMillis())
            .putBoolean(KEY_STATUS_OK, ok)
            .putString(KEY_STATUS_TEXT, text)
            .apply()
    }

    private fun describeError(error: Throwable): String = when (error) {
        is java.net.UnknownHostException -> "no internet connection"
        is java.net.SocketTimeoutException -> "the site took too long to answer"
        else -> error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
    }

    private fun downloadLaunchFeed(): String {
        val connection = (URL(SITE_LAUNCHES_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "SpaceCuriosity-Android/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) error("the site returned HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Selects the newest valid feed generation. A CDN or stale cache response cannot replace
     * a newer locally saved snapshot, and a feed older than a day is not used.
     */
    private fun freshestFeed(context: Context, downloaded: String?, nowMillis: Long): ParsedLaunchFeed? {
        val candidates = listOfNotNull(downloaded, prefs(context).getString(KEY_LAST_FEED, null)).distinct()
        val newest = candidates
            .mapNotNull { raw -> runCatching { parseLaunchFeed(raw) }.getOrNull() }
            .filter { LaunchFeedPolicy.isFresh(it.generatedAtMillis, nowMillis) }
            .maxByOrNull { it.generatedAtMillis } ?: return null
        if (downloaded == newest.raw) {
            prefs(context).edit().putString(KEY_LAST_FEED, newest.raw).apply()
        }
        return newest
    }

    private fun parseLaunchFeed(json: String): ParsedLaunchFeed {
        val root = JSONObject(json)
        require(root.optString("source") == "SpaceCuriosity") { "unexpected launch data source" }
        val generatedAt = IsoTime.parseMillis(root.optString("generated_at"))
            ?: error("launch data has no valid generation time")
        val launches = root.optJSONArray("launches") ?: JSONArray()
        val parsed = buildList {
            for (index in 0 until launches.length()) {
                val item = launches.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
                val url = item.optString("url").takeIf { it.isNotBlank() } ?: SCHEDULE_PAGE_URL
                val time = IsoTime.parseMillis(item.optString("launch_time")) ?: continue
                add(LaunchReminder(
                    id = id,
                    title = title,
                    url = url,
                    launchAtMillis = time,
                    precise = item.optBoolean("precise", false),
                    timePrecision = item.optString("time_precision", if (item.optBoolean("precise", false)) "minute" else "date"),
                    readiness = item.optString("readiness", "unreported"),
                    status = item.optString("status", "unknown"),
                    countdownEligible = item.optBoolean("countdown_eligible", false),
                    isLive = item.optBoolean("is_live", false)
                ))
            }
        }
        return ParsedLaunchFeed(json, generatedAt, parsed)
    }

    internal suspend fun handleAlarm(context: Context, intent: Intent) {
        if (intent.action == ACTION_TEST) {
            postTestNotification(context)
            return
        }
        if (!isEnabled(context) || !notificationsAllowed(context)) return
        val id = intent.data?.pathSegments?.firstOrNull() ?: intent.getStringExtra("launch_id") ?: return
        val stage = intent.data?.pathSegments?.getOrNull(1)?.toIntOrNull()
            ?: intent.getIntExtra("stage", -1)
        if (stage !in LaunchFeedPolicy.leadTimesSeconds.indices) return
        val title = intent.getStringExtra("title") ?: return
        val launchUrl = intent.getStringExtra("launch_url") ?: SCHEDULE_PAGE_URL
        val launchAt = intent.getLongExtra("launch_at", 0L)
        val scheduled = LaunchFeedRecord(
            id = id,
            title = title,
            url = launchUrl,
            launchAtMillis = launchAt,
            precise = intent.getBooleanExtra("precise", launchAt > 0L),
            timePrecision = intent.getStringExtra("time_precision") ?: "minute",
            readiness = intent.getStringExtra("readiness") ?: "unreported",
            status = intent.getStringExtra("status") ?: "scheduled",
            countdownEligible = intent.getBooleanExtra("countdown_eligible", false),
            isLive = intent.getBooleanExtra("is_live", false)
        )
        val now = System.currentTimeMillis()

        // Compare with the newest saved schedule. Never make delivery depend on a network
        // request completing at the reminder time.
        val savedLaunches = prefs(context).getString(KEY_LAST_FEED, null)?.let { feed ->
            runCatching { parseLaunchFeed(feed) }.getOrNull()?.launches
        }
        val savedLaunch = savedLaunches?.firstOrNull { it.id == id }
        if (savedLaunch != null && savedLaunch.launchAtMillis != launchAt) {
            // A later sync moved this launch; its new alarms replace this one.
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
            return
        }
        val current = savedLaunch ?: scheduled
        if (LaunchFeedPolicy.mayDeliver(current, launchAt, stage, now)) {
            postNotification(context, id, current.title, current.url, stage, launchAt, now, current.isLive, current.status)
        }
        if (stage == LaunchFeedPolicy.leadTimesSeconds.lastIndex) {
            val ids = prefs(context).getStringSet(KEY_SCHEDULED_IDS, emptySet()).orEmpty().toMutableSet()
            ids.remove(id)
            prefs(context).edit().putStringSet(KEY_SCHEDULED_IDS, ids).apply()
        }
        // Refresh after each alarm so provider changes update the next set of alarms.
        CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
    }

    private fun postNotification(
        context: Context,
        id: String,
        title: String,
        url: String,
        stage: Int,
        launchAt: Long,
        now: Long,
        isLive: Boolean,
        status: String
    ) {
        createNotificationChannel(context)
        val appIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("launch_url", url)
        }
        val openApp = PendingIntent.getActivity(
            context, requestCode(id, 4), appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val statusLabel = displayStatus(status)
        val remaining = launchAt - now
        val (headline, detail) = if (stage == LaunchFeedPolicy.leadTimesSeconds.lastIndex || remaining <= 30_000L) {
            if (isLive) "Happening now" to "$title is marked $statusLabel by the provider."
            else "Launch time" to "$title's published launch time has arrived. Provider status: $statusLabel."
        } else {
            val left = LaunchFeedPolicy.timeLeftLabel(remaining)
            "Launch in $left" to "$title has a published launch time in $left. Provider status: $statusLabel."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_spacecuriosity)
            .setContentTitle(headline)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(requestCode(id, stage), notification) }
    }

    private fun postTestNotification(context: Context) {
        if (!notificationsAllowed(context)) return
        createNotificationChannel(context)
        val openApp = PendingIntent.getActivity(
            context, TEST_NOTIFICATION_ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val timing = if (exactAlarmsAllowed(context)) "Precise timing is on." else
            "Precise timing is off, so real reminders may arrive late. Allow Alarms & reminders for SpaceCuriosity."
        val detail = "Launch alerts can reach this phone. $timing"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_spacecuriosity)
            .setContentTitle("Test launch alert")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification) }
    }

    private fun stageName(stage: Int): String = when (stage) {
        0 -> "24-hour"
        1 -> "1-hour"
        2 -> "10-minute"
        3 -> "1-minute"
        else -> "launch-time"
    }

    private fun plural(count: Int, one: String, many: String) = if (count == 1) "1 $one" else "$count $many"

    private fun displayStatus(status: String): String {
        val normalized = status.trim().lowercase().replace('_', '-').replace(' ', '-')
        return when (normalized) {
            "", "unknown", "unreported" -> "Not reported"
            "tbd", "to-be-determined" -> "To Be Determined"
            "tbc", "to-be-confirmed" -> "To Be Confirmed"
            "go", "go-for-launch" -> "Go for Launch"
            "no-go" -> "No-Go"
            else -> normalized.split('-').filter { it.isNotBlank() }
                .joinToString(" ") { it.replaceFirstChar { char -> char.titlecase() } }
                .ifBlank { "Scheduled" }
        }
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Launch alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Automatic reminders for upcoming SpaceCuriosity launches"
                }
            )
        }
    }
}

class LaunchAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LaunchAlerts.handleAlarm(context.applicationContext, intent)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class LaunchSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!LaunchAlerts.isEnabled(context)) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LaunchAlerts.syncFromSite(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Restores reminders after a reboot, clock change or app update, and when exact alarm access changes. */
class LaunchBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!LaunchAlerts.isEnabled(context)) return
        LaunchAlerts.schedulePeriodicRefresh(context)
        LaunchAlerts.rescheduleFromCache(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LaunchAlerts.syncFromSite(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
