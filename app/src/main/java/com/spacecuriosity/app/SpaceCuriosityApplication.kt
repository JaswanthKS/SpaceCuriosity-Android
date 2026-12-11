package com.spacecuriosity.app

import android.app.Application
import android.webkit.WebView
import com.spacecuriosity.app.notifications.ArticlePush
import com.spacecuriosity.app.notifications.LaunchAlerts

class SpaceCuriosityApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.spacecuriosity.app.data.DiskCache.attach(this)
        WebView.setWebContentsDebuggingEnabled(false)
        ArticlePush.refreshSubscription(this)
        LaunchAlerts.refreshSubscription(this)
    }
}

