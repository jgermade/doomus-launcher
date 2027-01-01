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
import com.doomus.launcher.model.CustomIconSpec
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

    private lateinit var launcherIconLoader: LauncherIconLoader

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
        launcherIconLoader = LauncherIconLoader(this, iconPackManager = iconPackManager)
        iconCache = IconCache(
            loader = launcherIconLoader,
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
            var previousCustomIcons: Map<String, CustomIconSpec> = emptyMap()
            var previousAccent: Long? = null
            layoutRepository.layout
                .map { it.customIcons to it.appearance.accentColor }
                .distinctUntilChanged()
                .collect { (customIcons, accentColor) ->
                    val accentChanged = previousAccent != null && previousAccent != accentColor
                    val changedKeys = (previousCustomIcons.keys + customIcons.keys).filter { k ->
                        previousCustomIcons[k] != customIcons[k] ||
                            (accentChanged && customIcons[k] == CustomIconSpec.Monochrome)
                    }
                    launcherIconLoader.customIcons = customIcons
                    launcherIconLoader.accentColorArgb = accentColor.toInt()
                    previousCustomIcons = customIcons
                    previousAccent = accentColor
                    if (changedKeys.isNotEmpty()) {
                        for (storageKey in changedKeys) {
                            val parts = storageKey.split('/', limit = 3)
                            val serial = parts.getOrNull(0)?.toLongOrNull()
                            val pkg = parts.getOrNull(1)
                            if (serial != null && !pkg.isNullOrBlank()) {
                                iconCache.invalidatePackage(pkg, serial)
                            }
                        }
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
