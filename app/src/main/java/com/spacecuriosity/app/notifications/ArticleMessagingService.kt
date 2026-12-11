package com.spacecuriosity.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.spacecuriosity.app.MainActivity
import com.spacecuriosity.app.R

class ArticleMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        ArticlePush.refreshSubscription(applicationContext)
        LaunchAlerts.refreshSubscription(applicationContext)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // Launch alerts from the AWS launch notifier share this Firebase service.
        if (LaunchPushPolicy.isLaunchMessage(message.data)) {
            LaunchAlerts.handlePush(applicationContext, message.data)
            return
        }
        if (!ArticlePush.isEnabled(applicationContext)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val data = message.data
        val title = message.notification?.title ?: data["title"] ?: "New from SpaceCuriosity"
        val body = message.notification?.body ?: data["body"] ?: "A new space story has been published."
        val articleUrl = data[ArticlePush.EXTRA_ARTICLE_URL]
            ?.takeIf { it.startsWith("https://www.spacecuriosity.com/") }
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            articleUrl?.let { putExtra(ArticlePush.EXTRA_ARTICLE_URL, it) }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            (data["post_id"] ?: title).hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ArticlePush.createChannel(this)
        val notification = NotificationCompat.Builder(this, getString(R.string.new_articles_channel_id))
            .setSmallIcon(R.drawable.ic_notification_spacecuriosity)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .build()
        runCatching {
            NotificationManagerCompat.from(this).notify((data["post_id"] ?: title).hashCode(), notification)
        }
    }
}
