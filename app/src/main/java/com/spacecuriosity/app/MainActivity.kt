package com.spacecuriosity.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.spacecuriosity.app.ui.SpaceCuriosityTheme
import com.spacecuriosity.app.ui.SpacePalette
import com.spacecuriosity.app.ui.SpaceRoot
import com.spacecuriosity.app.notifications.ArticlePush

class MainActivity : ComponentActivity() {
    private val notificationArticleUrl = mutableStateOf<String?>(null)
    private val notificationLaunchUrl = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationArticleUrl.value = intent.getStringExtra(ArticlePush.EXTRA_ARTICLE_URL)
        notificationLaunchUrl.value = intent.getStringExtra("launch_url")
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            SpaceCuriosityTheme {
                Surface(Modifier.fillMaxSize(), color = SpacePalette.Black) {
                    SpaceRoot(
                        notificationArticleUrl = notificationArticleUrl.value,
                        onNotificationArticleConsumed = { notificationArticleUrl.value = null },
                        notificationLaunchUrl = notificationLaunchUrl.value,
                        onNotificationLaunchConsumed = { notificationLaunchUrl.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationArticleUrl.value = intent.getStringExtra(ArticlePush.EXTRA_ARTICLE_URL)
        notificationLaunchUrl.value = intent.getStringExtra("launch_url")
    }
}
