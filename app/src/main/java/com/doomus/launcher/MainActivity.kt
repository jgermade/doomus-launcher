package com.doomus.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.doomus.launcher.ui.LauncherScreen
import com.doomus.launcher.ui.theme.DoomusTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Home screen should not finish on system back press.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // No-op on root home surface; Phase 1 will collapse an open panel here.
                }
            },
        )

        val app = application as DoomusApplication
        app.iconCache.updateDensity(resources.displayMetrics.densityDpi)

        setContent {
            DoomusTheme {
                LauncherScreen(
                    appRepository = app.appRepository,
                    iconCache = app.iconCache,
                )
            }
        }
    }
}
