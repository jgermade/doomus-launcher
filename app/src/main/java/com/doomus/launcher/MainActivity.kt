package com.doomus.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.ui.LauncherScreen
import com.doomus.launcher.ui.theme.DoomusTheme
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {

    private val homeReturnEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    private var wasStopped = false

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val app = application as DoomusApplication
        app.widgetHostController.handleBindResult(
            activity = this,
            resultOk = result.resultCode == RESULT_OK,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as DoomusApplication
        app.iconCache.updateDensity(resources.displayMetrics.densityDpi)

        setContent {
            val uiState by app.launcherController.uiState.collectAsStateWithLifecycle()
            DoomusTheme(accentColor = Color(uiState.appearance.accentColor)) {
                LauncherScreen(
                    controller = app.launcherController,
                    iconCache = app.iconCache,
                    widgetHostController = app.widgetHostController,
                    onRequestAddWidget = { providerInfo, desiredPlacement, onError ->
                        app.widgetHostController.beginAddWidget(
                            activity = this,
                            providerInfo = providerInfo,
                            desiredPlacement = desiredPlacement,
                            launchBindIntent = { bindIntent ->
                                bindWidgetLauncher.launch(bindIntent)
                            },
                            onCommitted = { appWidgetId, placement ->
                                app.launcherController.addDesktopWidget(appWidgetId, placement)
                            },
                            onCancelled = { reason ->
                                if (reason != null) onError()
                            },
                        )
                    },
                    onRequestConfigureWidget = { appWidgetId, onError ->
                        app.widgetHostController.reconfigureWidget(
                            activity = this,
                            appWidgetId = appWidgetId,
                            onError = { onError() },
                        )
                    },
                    homeReturnEvents = homeReturnEvents,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val app = application as DoomusApplication
        app.widgetHostController.startListening()
        if (wasStopped) {
            wasStopped = false
            // Returned from another app: snap cleanly back to Dock if enabled.
            homeReturnEvents.tryEmit(false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Home pressed while already on launcher: animate smoothly back to Dock if enabled.
            homeReturnEvents.tryEmit(true)
        }
    }

    override fun onStop() {
        super.onStop()
        wasStopped = true
        val app = application as DoomusApplication
        app.widgetHostController.stopListening()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WidgetHostController.REQUEST_CODE_CONFIGURE_WIDGET) {
            val app = application as DoomusApplication
            app.widgetHostController.handleConfigureResult(resultCode == RESULT_OK)
        }
    }
}
