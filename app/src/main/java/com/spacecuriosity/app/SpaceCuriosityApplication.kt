package com.spacecuriosity.app

import android.app.Application
import android.webkit.WebView

class SpaceCuriosityApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WebView.setWebContentsDebuggingEnabled(false)
    }
}
