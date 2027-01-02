package com.doomus.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.model.DefaultDesktopWidgets
import com.doomus.launcher.ui.LauncherScreen
import com.doomus.launcher.ui.theme.DoomusTheme
import com.doomus.launcher.widgets.DoomusWidgetStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val homeReturnEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    private val statusMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    private var wasStopped = false
    private var initialSeedChecked = false

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val app = application as DoomusApplication
        app.widgetHostController.handleBindResult(
            activity = this,
            resultOk = result.resultCode == RESULT_OK,
        )
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as DoomusApplication
        lifecycleScope.launch {
            val payload = app.launcherController.exportLayoutJson(
                widgetProviderLookup = app.widgetHostController::getWidgetProviderKey,
            )
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Null output stream")
                }.isSuccess
            }
            statusMessages.tryEmit(
                getString(if (ok) R.string.backup_export_success else R.string.backup_export_error),
            )
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = application as DoomusApplication
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
            }
            if (text == null) {
                statusMessages.tryEmit(getString(R.string.backup_import_error))
                return@launch
            }
            val result = app.launcherController.importLayoutJson(text)
            val widgetsToRestore = result.getOrElse {
                statusMessages.tryEmit(getString(R.string.backup_import_error))
                return@launch
            }
            markInitialWidgetsSeeded()
            if (widgetsToRestore.isEmpty()) {
                statusMessages.tryEmit(getString(R.string.backup_import_success))
                return@launch
            }
            app.widgetHostController.restoreWidgets(
                activity = this@MainActivity,
                entries = widgetsToRestore,
                launchBindIntent = { bindIntent -> bindWidgetLauncher.launch(bindIntent) },
                onWidgetRestored = { appWidgetId, placement ->
                    lifecycleScope.launch {
                        app.launcherController.addRestoredDesktopWidget(appWidgetId, placement)
                    }
                },
                onFinished = { restoredCount, skippedCount ->
                    val message = when {
                        skippedCount == 0 -> getString(R.string.backup_import_success)
                        restoredCount > 0 -> getString(
                            R.string.backup_import_success_partial,
                            restoredCount,
                            skippedCount,
                        )
                        else -> getString(R.string.backup_import_widgets_unavailable, skippedCount)
                    }
                    statusMessages.tryEmit(message)
                },
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as DoomusApplication
        app.iconCache.updateDensity(resources.displayMetrics.densityDpi)

        setContent {
            val uiState by app.launcherController.uiState.collectAsStateWithLifecycle()
            DoomusTheme(
                accentColor = Color(uiState.appearance.accentColor),
                panelBgColor = Color(uiState.appearance.panelBgColor),
                panelTextColor = Color(uiState.appearance.panelTextColor),
            ) {
                LauncherScreen(
                    controller = app.launcherController,
                    iconCache = app.iconCache,
                    widgetHostController = app.widgetHostController,
                    iconPackManager = app.iconPackManager,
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
                    onRequestExportBackup = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        exportBackupLauncher.launch("doomus-backup-$stamp.json")
                    },
                    onRequestImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    statusMessages = statusMessages,
                    homeReturnEvents = homeReturnEvents,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val app = application as DoomusApplication
        app.widgetHostController.startListening()
        maybeSeedInitialWidgets(app)
        if (wasStopped) {
            wasStopped = false
            // Returned from another app: snap cleanly back to Dock if enabled.
            homeReturnEvents.tryEmit(false)
        }
    }

    private fun markInitialWidgetsSeeded() {
        initialSeedChecked = true
        getSharedPreferences(ONBOARDING_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INITIAL_WIDGETS_SEEDED, true)
            .apply()
    }

    private fun maybeSeedInitialWidgets(app: DoomusApplication) {
        if (initialSeedChecked) return
        initialSeedChecked = true
        val prefs = getSharedPreferences(ONBOARDING_PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INITIAL_WIDGETS_SEEDED, false)) return

        lifecycleScope.launch {
            val layout = app.layoutRepository.layout.first()
            markInitialWidgetsSeeded()
            if (!DefaultDesktopWidgets.shouldSeedInitialWidgets(alreadySeeded = false, layout = layout)) {
                return@launch
            }
            val defaults = DefaultDesktopWidgets.initialEntries(
                packageName = packageName,
                columns = layout.appearance.clamped().gridColumns,
                userSerial = app.appRepository.personalUserSerial,
            )
            app.widgetHostController.restoreWidgets(
                activity = this@MainActivity,
                entries = defaults,
                launchBindIntent = { bindIntent -> bindWidgetLauncher.launch(bindIntent) },
                onWidgetRestored = { appWidgetId, placement ->
                    lifecycleScope.launch {
                        app.launcherController.addRestoredDesktopWidget(appWidgetId, placement)
                    }
                },
                onFinished = { restoredCount, _ ->
                    if (restoredCount > 0) {
                        DoomusWidgetStyle.refreshAllBuiltinWidgets(this@MainActivity)
                    }
                },
            )
        }
    }

    companion object {
        private const val ONBOARDING_PREFS_NAME = "doomus_onboarding"
        private const val KEY_INITIAL_WIDGETS_SEEDED = "initial_widgets_seeded"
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
