package com.spacecuriosity.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.spacecuriosity.app.R

object ArticlePush {
    const val EXTRA_ARTICLE_URL = "article_url"
    const val TOPIC = "spacecuriosity_news"
    private const val PREFS = "article_push_preferences"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_STATUS = "subscription_status"

    fun isConfigured(context: Context): Boolean = runCatching {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    }.getOrDefault(false)

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun subscriptionStatus(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STATUS, "") ?: ""

    fun setEnabled(context: Context, enabled: Boolean, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        if (!isConfigured(context)) {
            val message = "Firebase is not configured in this app build."
            saveStatus(context, message)
            onComplete(false, message)
            return
        }
        createChannel(context)
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
        }.onSuccess { task ->
            task.addOnCompleteListener { completed ->
                if (completed.isSuccessful) {
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putBoolean(KEY_ENABLED, enabled).apply()
                    val message = if (enabled) "Subscribed to article alerts. Android notification settings and Do Not Disturb can still block delivery." else "Article alerts are off."
                    saveStatus(context, message)
                    onComplete(true, message)
                } else {
                    val message = if (enabled) {
                        "Firebase could not enable article alerts. Check your connection and try again."
                    } else {
                        // Keep local delivery disabled even when the remote unsubscribe needs another attempt.
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_ENABLED, false).apply()
                        "Alerts are off on this device; Firebase could not confirm the unsubscribe."
                    }
                    saveStatus(context, message)
                    onComplete(false, message)
                }
            }
        }.onFailure {
            val message = "Firebase could not ${if (enabled) "enable" else "disable"} article alerts."
            if (!enabled) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, false).apply()
            saveStatus(context, message)
            onComplete(false, message)
        }
    }

    fun refreshSubscription(context: Context, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        if (!isConfigured(context)) return
        val enabled = isEnabled(context)
        runCatching {
            if (enabled) FirebaseMessaging.getInstance().subscribeToTopic(TOPIC)
            else FirebaseMessaging.getInstance().unsubscribeFromTopic(TOPIC)
        }.onSuccess { task ->
            task.addOnCompleteListener { completed ->
                val message = if (completed.isSuccessful) {
                    if (enabled) "Subscribed to article alerts. Android notification settings and Do Not Disturb can still block delivery." else "Article alerts are off."
                } else {
                    if (enabled) "Firebase could not confirm the article-alert subscription. Open the app to retry."
                    else "Firebase could not confirm the article-alert unsubscribe."
                }
                saveStatus(context, message)
                onComplete(completed.isSuccessful, message)
            }
        }.onFailure {
            val message = "Firebase could not refresh article alerts. Open the app to retry."
            saveStatus(context, message)
            onComplete(false, message)
        }
    }

    private fun saveStatus(context: Context, status: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_STATUS, status).apply()
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(context.getString(R.string.new_articles_channel_id)) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    context.getString(R.string.new_articles_channel_id),
                    context.getString(R.string.new_articles_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Notifications when SpaceCuriosity publishes a new story" }
            )
        }
    }
}

