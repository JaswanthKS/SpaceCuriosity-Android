package com.spacecuriosity.app

import android.app.Application
import android.webkit.WebView
import com.spacecuriosity.app.notifications.ArticlePush

class SpaceCuriosityApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WebView.setWebContentsDebuggingEnabled(false)
        ArticlePush.refreshSubscription(this)
    }
}

