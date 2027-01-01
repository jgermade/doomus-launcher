package com.doomus.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.ui.LauncherScreen
import com.doomus.launcher.ui.theme.DoomusTheme

class MainActivity : ComponentActivity() {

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
            DoomusTheme {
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
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val app = application as DoomusApplication
        app.widgetHostController.startListening()
    }

    override fun onStop() {
        super.onStop()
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
