package com.spacecuriosity.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.spacecuriosity.app.ui.SpaceCuriosityTheme
import com.spacecuriosity.app.ui.SpacePalette
import com.spacecuriosity.app.ui.SpaceRoot
import com.spacecuriosity.app.notifications.ArticlePush
import com.spacecuriosity.app.widgets.StationWidget

class MainActivity : ComponentActivity() {
    private val notificationArticleUrl = mutableStateOf<String?>(null)
    private val notificationLaunchUrl = mutableStateOf<String?>(null)
    private val notificationLaunchId = mutableStateOf<String?>(null)
    private val widgetPage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.spacecuriosity.app.data.LaunchLibrary.attach(this)
        notificationArticleUrl.value = intent.getStringExtra(ArticlePush.EXTRA_ARTICLE_URL)
        notificationLaunchUrl.value = intent.getStringExtra("launch_url")
        notificationLaunchId.value = intent.getStringExtra("launch_id")
        if (savedInstanceState == null) widgetPage.value = pageFrom(intent)
        // Draw behind transparent system bars with light icons; screens pad themselves with insets.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            SpaceCuriosityTheme {
                Surface(Modifier.fillMaxSize(), color = SpacePalette.Black) {
                    SpaceRoot(
                        notificationArticleUrl = notificationArticleUrl.value,
                        onNotificationArticleConsumed = { notificationArticleUrl.value = null },
                        notificationLaunchUrl = notificationLaunchUrl.value,
                        notificationLaunchId = notificationLaunchId.value,
                        onNotificationLaunchConsumed = {
                            notificationLaunchUrl.value = null
                            notificationLaunchId.value = null
                        },
                        widgetPage = widgetPage.value,
                        onWidgetPageConsumed = { widgetPage.value = null }
                    )
                }
            }
        }
    }

    /** The page a tapped widget asks for. Other apps can start this activity, so only the widgets' own pages count. */
    private fun pageFrom(intent: android.content.Intent): String? =
        intent.getStringExtra(StationWidget.EXTRA_PAGE)?.takeIf { it in StationWidget.PAGES }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetPage.value = pageFrom(intent)
        notificationArticleUrl.value = intent.getStringExtra(ArticlePush.EXTRA_ARTICLE_URL)
        notificationLaunchUrl.value = intent.getStringExtra("launch_url")
        notificationLaunchId.value = intent.getStringExtra("launch_id")
    }
}
