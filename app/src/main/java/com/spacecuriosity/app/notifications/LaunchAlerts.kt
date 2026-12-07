package com.spacecuriosity.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

private typealias LaunchReminder = LaunchFeedRecord

object LaunchAlerts {
    const val ACTION_SYNC = "com.spacecuriosity.app.action.SYNC_LAUNCH_ALERTS"
    private const val SITE_LAUNCHES_URL = "https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json"
    private const val PREFS = "launch_alert_preferences"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_FEED = "last_feed"
    private const val KEY_SCHEDULED_IDS = "scheduled_ids"
    private const val CHANNEL_ID = "spacecuriosity_launch_alerts"
    private const val DEBUG_TEST_LAUNCH_ID = "__spacecuriosity_debug_alert_test__"
    private const val SYNC_REQUEST_CODE = 84521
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
        }
    }

    suspend fun syncFromSite(context: Context): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext) || !notificationsAllowed(appContext) || !launchAlertsChannelAllowed(appContext)) return@withContext 0

        val downloaded = runCatching { downloadLaunchFeed() }.getOrNull()
        val now = System.currentTimeMillis()
        val selected = freshestFeed(appContext, downloaded, now) ?: return@withContext 0
        val launches = selected.second
        scheduleLaunches(appContext, launches)
        launches.count { LaunchFeedPolicy.remindersEligible(it) &&
            it.launchAtMillis > now && it.launchAtMillis <= now + SCHEDULE_WINDOW }
    }

    fun rescheduleFromCache(context: Context) {
        if (!isEnabled(context) || !notificationsAllowed(context) || !launchAlertsChannelAllowed(context)) return
        val feed = prefs(context).getString(KEY_LAST_FEED, null) ?: return
        runCatching { parseLaunchFeed(feed, System.currentTimeMillis()) }.onSuccess { scheduleLaunches(context, it) }
    }

    fun refresh(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            syncFromSite(context.applicationContext)
        }
    }

    fun scheduleDebugTestReminders(context: Context): Boolean {
        val appContext = context.applicationContext
        val isDebuggable = (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!isDebuggable || !isEnabled(appContext) || !notificationsAllowed(appContext) ||
            !launchAlertsChannelAllowed(appContext)
        ) return false

        createNotificationChannel(appContext)
        val launchAt = System.currentTimeMillis() + 90_000L
        val testLaunch = LaunchReminder(
            id = DEBUG_TEST_LAUNCH_ID,
            title = "SpaceCuriosity test mission",
            url = "https://www.spacecuriosity.com/launch-schedule/",
            launchAtMillis = launchAt,
            precise = true,
            timePrecision = "minute",
            readiness = "unreported",
            status = "scheduled",
            countdownEligible = false,
            isLive = false
        )
        scheduleLaunchAlarm(appContext, testLaunch, 3)
        scheduleLaunchAlarm(appContext, testLaunch, 4)
        return true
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

    private fun scheduleLaunches(context: Context, launches: List<LaunchReminder>) {
        cancelScheduledAlarms(context)
        val now = System.currentTimeMillis()
        val eligible = launches.filter { it.url.startsWith("https://www.spacecuriosity.com/") }
        val ids = mutableSetOf<String>()
        eligible.forEach { launch ->
            val plans = LaunchFeedPolicy.planAlarms(launch, now, SCHEDULE_WINDOW)
            plans.forEach { plan -> scheduleLaunchAlarm(context, launch, plan.stage) }
            if (plans.isNotEmpty()) ids += launch.id
        }
        prefs(context).edit().putStringSet(KEY_SCHEDULED_IDS, ids).apply()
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
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = launchPendingIntent(context, launch.id, stage, PendingIntent.FLAG_UPDATE_CURRENT, launch) ?: return
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && exactAlarmsAllowed(context) ->
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
            else -> alarmManager.setExact(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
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
            action = "com.spacecuriosity.app.action.LAUNCH_REMINDER"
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
            if (connection.responseCode !in 200..299) error("SpaceCuriosity launch cache returned ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Selects the newest valid feed generation. A CDN or stale cache response cannot replace
     * a newer locally validated provider snapshot.
     */
    private fun freshestFeed(
        context: Context,
        downloaded: String?,
        nowMillis: Long
    ): Pair<String, List<LaunchReminder>>? {
        val candidates = listOfNotNull(
            downloaded,
            prefs(context).getString(KEY_LAST_FEED, null)
        ).distinct()
        val valid = candidates.mapNotNull { raw ->
            runCatching {
                val parsed = parseLaunchFeed(raw, nowMillis)
                val generated = Instant.parse(JSONObject(raw).getString("generated_at")).toEpochMilli()
                Triple(raw, parsed, generated)
            }.getOrNull()
        }.maxByOrNull { it.third } ?: return null

        if (downloaded == valid.first) {
            prefs(context).edit().putString(KEY_LAST_FEED, valid.first).apply()
        }
        return valid.first to valid.second
    }

    private fun parseLaunchFeed(json: String, nowMillis: Long): List<LaunchReminder> {
        val root = JSONObject(json)
        require(root.optString("source") == "SpaceCuriosity") { "Unexpected launch data source" }
        val generatedAt = runCatching { Instant.parse(root.optString("generated_at")).toEpochMilli() }.getOrNull()
            ?: error("Launch feed has no valid generation time")
        require(LaunchFeedPolicy.isFresh(generatedAt, nowMillis)) { "Launch feed is stale" }
        val launches = root.optJSONArray("launches") ?: JSONArray()
        return buildList {
            for (index in 0 until launches.length()) {
                val item = launches.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
                val url = item.optString("url").takeIf { it.isNotBlank() } ?: continue
                val timeText = item.optString("launch_time").takeIf { it.isNotBlank() } ?: continue
                val time = runCatching { Instant.parse(timeText).toEpochMilli() }.getOrNull() ?: continue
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
    }

    internal suspend fun handleAlarm(context: Context, intent: Intent) {
        if (!isEnabled(context) || !notificationsAllowed(context)) return
        val id = intent.data?.pathSegments?.firstOrNull() ?: intent.getStringExtra("launch_id") ?: return
        val stage = intent.data?.pathSegments?.getOrNull(1)?.toIntOrNull()
            ?: intent.getIntExtra("stage", -1)
        if (stage !in LaunchFeedPolicy.leadTimesSeconds.indices) return
        val title = intent.getStringExtra("title") ?: return
        val launchUrl = intent.getStringExtra("launch_url") ?: "https://www.spacecuriosity.com/launch-schedule/"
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
        if (stage + 1 in LaunchFeedPolicy.leadTimesSeconds.indices &&
            launchAt - LaunchFeedPolicy.leadTimesSeconds[stage + 1] * 1000L <= now + 30_000L
        ) {
            // All stages have their own alarm. Ignore an earlier reminder if the next one is due.
            return
        }

        // Use the validated schedule snapshot attached to this local alarm. Never make delivery
        // depend on a network request completing at the reminder time.
        val isDebugTest = id == DEBUG_TEST_LAUNCH_ID
        val cachedLaunches = if (isDebugTest) null else prefs(context).getString(KEY_LAST_FEED, null)?.let { feed ->
            runCatching { parseLaunchFeed(feed, now) }.getOrNull()
        }
        val cachedLaunch = cachedLaunches?.firstOrNull { it.id == id }
        if (cachedLaunches != null && cachedLaunch == null) {
            // A fresh provider snapshot removed this event; its old alarm is obsolete.
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
            return
        }
        if (cachedLaunch != null && cachedLaunch.launchAtMillis != launchAt) {
            // A recent sync already moved this launch; the old alarm is obsolete.
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
            return
        }
        val current = cachedLaunch ?: scheduled
        if (!LaunchFeedPolicy.mayDeliver(current, launchAt, stage, now)) {
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
            return
        }

        postNotification(context, id, current.title, current.url, stage, current.isLive, current.status)
        if (!isDebugTest && stage == LaunchFeedPolicy.leadTimesSeconds.lastIndex) {
            val ids = prefs(context).getStringSet(KEY_SCHEDULED_IDS, emptySet()).orEmpty().toMutableSet()
            ids.remove(id)
            prefs(context).edit().putStringSet(KEY_SCHEDULED_IDS, ids).apply()
        }
        if (!isDebugTest) {
            // Refresh after delivery so provider changes update the next set of alarms.
            CoroutineScope(Dispatchers.IO).launch { syncFromSite(context.applicationContext) }
        }
    }

    private fun postNotification(
        context: Context, id: String, title: String, url: String, stage: Int, isLive: Boolean, status: String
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
        val (headline, detail) = when (stage) {
            0 -> "Launch in 24 hours" to "$title has a published launch time in 24 hours. Provider status: $statusLabel."
            1 -> "Launch in 1 hour" to "$title has a published launch time in 1 hour. Provider status: $statusLabel."
            2 -> "Launch in 10 minutes" to "$title has a published launch time in 10 minutes. Provider status: $statusLabel."
            3 -> "Launch in 1 minute" to "$title has a published launch time in 1 minute. Provider status: $statusLabel."
            else -> if (isLive) "Happening now" to "$title is marked $statusLabel by the provider."
                else "Published launch time" to "$title's published launch time has arrived. Provider status: $statusLabel."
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
