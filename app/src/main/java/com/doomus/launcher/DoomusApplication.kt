package com.doomus.launcher

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.compose.ui.graphics.ImageBitmap
import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.data.IconPackManager
import com.doomus.launcher.data.LauncherAppsSource
import com.doomus.launcher.data.LauncherIconLoader
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.data.WidgetHostController
import com.doomus.launcher.ui.LauncherController
import com.doomus.launcher.widgets.DoomusWidgetStyle
import com.doomus.launcher.widgets.DoomusWidgetStyleConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DoomusApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var iconPackManager: IconPackManager
        private set

    lateinit var iconCache: IconCache<ImageBitmap>
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var layoutRepository: LayoutRepository
        private set

    lateinit var widgetHostController: WidgetHostController
        private set

    lateinit var launcherController: LauncherController
        private set

    override fun onCreate() {
        super.onCreate()
        val densityDpi = resources.displayMetrics.densityDpi
        iconPackManager = IconPackManager(context = this)
        iconCache = IconCache(
            loader = LauncherIconLoader(this, iconPackManager = iconPackManager),
            initialDensityDpi = densityDpi,
        )
        appRepository = AppRepository(
            appSource = LauncherAppsSource(this),
            onPackageInvalidated = { packageName, userSerial ->
                iconCache.invalidatePackage(packageName, userSerial)
            },
            scope = applicationScope,
        )
        layoutRepository = LayoutRepository.create(
            context = this,
            scope = applicationScope,
        )
        widgetHostController = WidgetHostController(context = this)
        launcherController = LauncherController(
            appRepository = appRepository,
            layoutRepository = layoutRepository,
            scope = applicationScope,
            onWidgetDeleted = widgetHostController::deleteWidget,
        )

        applicationScope.launch {
            layoutRepository.layout
                .map { it.appearance.iconPackPackage }
                .distinctUntilChanged()
                .collect { packPackage ->
                    val changed = iconPackManager.setActivePack(packPackage)
                    if (changed) {
                        iconCache.clear()
                    }
                }
        }

        applicationScope.launch {
            layoutRepository.layout
                .map { layout ->
                    DoomusWidgetStyleConfig(
                        bgColor = layout.appearance.widgetBgColor,
                        textColor = layout.appearance.widgetTextColor,
                        accentColor = layout.appearance.accentColor,
                    )
                }
                .distinctUntilChanged()
                .collect { style ->
                    DoomusWidgetStyle.writeAndRefresh(this@DoomusApplication, style)
                }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            iconCache.clear()
            widgetHostController.clearPreviewCache()
        }
    }
}
