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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Launch alerts are pushed by the SpaceCuriosity launch notifier on AWS through Firebase
 * Cloud Messaging: 24 hours, 1 hour, 10 minutes and 1 minute before launch, at launch time,
 * and when a launch moves. The phone only subscribes to the topic and shows what arrives, so
 * delivery no longer depends on Android alarm timing or "Alarms & reminders" access.
 */
object LaunchAlerts {
    const val TOPIC = "spacecuriosity_launches"
    private const val PREFS = "launch_alert_preferences"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_STATUS_TEXT = "subscription_status"
    private const val KEY_STATUS_OK = "subscription_ok"
    private const val KEY_LAST_PUSH_AT = "last_push_at"
    private const val KEY_LAST_PUSH_TEXT = "last_push_text"
    private const val KEY_LEGACY_CLEARED = "legacy_alarms_cleared_v22"
    private const val CHANNEL_ID = "spacecuriosity_launch_alerts"
    private const val SAMPLE_NOTIFICATION_ID = 84523
    private const val TEST_NOTIFICATION_ID = 84524
    private const val CONNECTED = "Connected. SpaceCuriosity sends launch alerts to this phone."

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

    /** Turns alerts on or off for this phone by joining or leaving the launch topic. */
    fun setEnabled(context: Context, enabled: Boolean, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        val appContext = context.applicationContext
        if (!enabled) {
            // Stop showing alerts right away, even if Firebase confirms the unsubscribe later.
            prefs(appContext).edit().putBoolean(KEY_ENABLED, false).apply()
        }
        if (!ArticlePush.isConfigured(appContext)) {
            val message = "Firebase is not configured in this app build, so launch alerts can't connect."
            saveStatus(appContext, false, message)
            onComplete(false, message)
            return
        }
        if (enabled) createNotificationChannel(appContext)
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
        }.onSuccess { task ->
            task.addOnCompleteListener { completed ->
                val ok = completed.isSuccessful
                if (enabled && ok) prefs(appContext).edit().putBoolean(KEY_ENABLED, true).apply()
                val message = when {
                    enabled && ok -> CONNECTED
                    enabled -> "Couldn't connect to launch alerts. Check your internet connection and try again."
                    ok -> "Launch alerts are off."
                    else -> "Launch alerts are off on this phone. Firebase will confirm when it's online."
                }
                saveStatus(appContext, ok, message)
                onComplete(if (enabled) ok else true, message)
            }
        }.onFailure {
            val message = if (enabled) "Couldn't connect to launch alerts. Try again." else "Launch alerts are off."
            saveStatus(appContext, !enabled, message)
            onComplete(!enabled, message)
        }
    }

    /**
     * Keeps the topic subscription in step with the switch (Firebase can drop it after a
     * reinstall or token change) and removes reminders scheduled by app 1.0.21 and earlier.
     */
    fun refreshSubscription(context: Context) {
        val appContext = context.applicationContext
        runCatching { clearLegacyAlarms(appContext) }
        if (!ArticlePush.isConfigured(appContext)) return
        val enabled = isEnabled(appContext)
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
        }.onSuccess { task ->
            task.addOnCompleteListener { completed ->
                if (!enabled) return@addOnCompleteListener
                if (completed.isSuccessful) {
                    saveStatus(appContext, true, CONNECTED)
                } else {
                    saveStatus(appContext, false, "Couldn't confirm the launch alert connection. Open the app with internet on to retry.")
                }
            }
        }
    }

    /** Called by the Firebase messaging service for launch messages. */
    fun handlePush(context: Context, data: Map<String, String>) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext) || !notificationsAllowed(appContext)) return
        val push = LaunchPushPolicy.parse(data) ?: return
        val now = System.currentTimeMillis()
        if (!LaunchPushPolicy.shouldShow(push, now)) return
        createNotificationChannel(appContext)
        val headline = LaunchPushPolicy.headline(push, now)
        val body = LaunchPushPolicy.body(push, now) { formatWhen(it, now) }
        val isTest = push.type == LaunchPushPolicy.TYPE_TEST
        val notificationId = if (isTest) TEST_NOTIFICATION_ID else (push.launchId.ifBlank { push.title }.hashCode() and 0x7fffffff)
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!isTest) putExtra("launch_url", push.url)
        }
        val openApp = PendingIntent.getActivity(
            appContext, notificationId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_spacecuriosity)
            .setContentTitle(headline)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        // A later reminder for the same launch replaces the earlier one in the shade.
        runCatching { NotificationManagerCompat.from(appContext).notify(notificationId, notification) }
        prefs(appContext).edit()
            .putLong(KEY_LAST_PUSH_AT, now)
            .putString(KEY_LAST_PUSH_TEXT, headline)
            .apply()
    }

    /** Shows a local sample so the person can check how alerts look and that the channel is on. */
    fun showSampleAlert(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!notificationsAllowed(appContext)) return false
        createNotificationChannel(appContext)
        val detail = "This is how launch alerts look. Real alerts come from SpaceCuriosity 24 hours, 1 hour, 10 minutes and 1 minute before launch."
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_spacecuriosity)
            .setContentTitle("Sample launch alert")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        val shown = runCatching { NotificationManagerCompat.from(appContext).notify(SAMPLE_NOTIFICATION_ID, notification) }.isSuccess
        return shown && launchAlertsChannelAllowed(appContext)
    }

    fun statusLines(context: Context): List<String> {
        val preferences = prefs(context)
        val now = System.currentTimeMillis()
        val lines = mutableListOf<String>()
        preferences.getString(KEY_STATUS_TEXT, null)?.let { lines += it }
        val lastAt = preferences.getLong(KEY_LAST_PUSH_AT, 0L)
        val lastText = preferences.getString(KEY_LAST_PUSH_TEXT, null)
        if (lastAt > 0L && lastText != null) {
            lines += "Last alert received ${formatWhen(lastAt, now)}: $lastText"
        } else if (isEnabled(context)) {
            lines += "No launch alert received on this phone yet."
        }
        return lines
    }

    fun formatWhen(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(date)
        return when (date.toLocalDate()) {
            today -> "today at $time"
            today.plusDays(1) -> "tomorrow at $time"
            today.minusDays(1) -> "yesterday at $time"
            else -> DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()).format(date) + " at $time"
        }
    }

    private fun saveStatus(context: Context, ok: Boolean, text: String) {
        prefs(context).edit().putBoolean(KEY_STATUS_OK, ok).putString(KEY_STATUS_TEXT, text).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Launch alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders before upcoming SpaceCuriosity launches"
                }
            )
        }
    }

    /** Cancels the on-phone reminders that app 1.0.21 and earlier scheduled with AlarmManager. */
    private fun clearLegacyAlarms(context: Context) {
        val preferences = prefs(context)
        if (preferences.getBoolean(KEY_LEGACY_CLEARED, false)) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val ids = preferences.getStringSet("scheduled_ids", emptySet()).orEmpty().toList()
        ids.forEach { id ->
            (0..4).forEach { stage ->
                val intent = Intent(context, LaunchAlertReceiver::class.java).apply {
                    action = "com.spacecuriosity.app.action.LAUNCH_REMINDER"
                    data = Uri.parse("spacecuriosity://reminder/${Uri.encode(id)}/$stage")
                }
                PendingIntent.getBroadcast(
                    context, ("$id#$stage".hashCode() and 0x7fffffff), intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )?.let(alarmManager::cancel)
            }
        }
        val sync = Intent(context, LaunchSyncReceiver::class.java).apply {
            action = "com.spacecuriosity.app.action.SYNC_LAUNCH_ALERTS"
            data = Uri.parse("spacecuriosity://launch-alert-sync")
        }
        PendingIntent.getBroadcast(context, 84521, sync, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let(alarmManager::cancel)
        preferences.edit()
            .remove("scheduled_ids").remove("last_feed").remove("status_at").remove("status_ok")
            .remove("status_text").remove("feed_generated_at").remove("next_reminder_at").remove("next_reminder_text")
            .putBoolean(KEY_LEGACY_CLEARED, true)
            .apply()
    }
}

/** Receives leftover alarms from app 1.0.21 and earlier; they are ignored and cancelled on start. */
class LaunchAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}

/** Receives the leftover 15-minute refresh alarm from app 1.0.21 and earlier; ignored. */
class LaunchSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
