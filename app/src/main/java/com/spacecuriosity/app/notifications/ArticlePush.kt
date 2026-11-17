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

    fun isConfigured(context: Context): Boolean = runCatching {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    }.getOrDefault(false)

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (!isConfigured(context)) return
        createChannel(context)
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) messaging.subscribeToTopic(TOPIC) else messaging.unsubscribeFromTopic(TOPIC)
        }
    }

    fun refreshSubscription(context: Context) {
        if (isEnabled(context) && isConfigured(context)) {
            runCatching { FirebaseMessaging.getInstance().subscribeToTopic(TOPIC) }
        }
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
