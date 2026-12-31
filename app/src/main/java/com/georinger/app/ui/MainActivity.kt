package com.georinger.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GeoThemeManager.load(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            GeoRingerTheme {
                GeoRingerApp()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Fires the instant the user starts swiping home so the icon updates during the transition
        GeoThemeManager.applyPendingLauncherIconIfNeeded(applicationContext)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            GeoThemeManager.applyPendingLauncherIconIfNeeded(applicationContext)
        }
    }
}
