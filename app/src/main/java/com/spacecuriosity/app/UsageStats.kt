package com.spacecuriosity.app

import android.content.Context
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Whether the app may send screen views to Firebase Analytics. On by default; the switch is in Explore → About.
 * Turning it off stops collection (Firebase keeps that setting across launches) and clears the analytics data
 * stored on the phone, including its app-instance ID.
 */
object UsageStats {
    private const val PREFS = "privacy"
    private const val KEY = "usage_stats"

    fun enabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun set(context: Context, on: Boolean) {
        val ctx = context.applicationContext
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
        runCatching {
            val analytics = FirebaseAnalytics.getInstance(ctx)
            analytics.setAnalyticsCollectionEnabled(on)
            if (!on) analytics.resetAnalyticsData()
        }
    }
}
