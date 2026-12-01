package com.momentum.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.momentum.app.feature.app.MomentumApp

class MainActivity : ComponentActivity() {

    private var deepLink: String? by mutableStateOf(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        deepLink = intent?.data?.toString()?.takeIf { it.startsWith("momentum://") }
        val container = (application as MomentumApplication).container
        setContent {
            MomentumApp(
                container = container,
                deepLink = deepLink,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = intent.data?.toString()?.takeIf { it.startsWith("momentum://") }
    }
}
