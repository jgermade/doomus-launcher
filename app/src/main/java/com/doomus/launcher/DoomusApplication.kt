package com.doomus.launcher

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.compose.ui.graphics.ImageBitmap
import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.IconCache
import com.doomus.launcher.data.LauncherAppsSource
import com.doomus.launcher.data.LauncherIconLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DoomusApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var iconCache: IconCache<ImageBitmap>
        private set

    lateinit var appRepository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val densityDpi = resources.displayMetrics.densityDpi
        iconCache = IconCache(
            loader = LauncherIconLoader(this),
            initialDensityDpi = densityDpi,
        )
        appRepository = AppRepository(
            appSource = LauncherAppsSource(this),
            onPackageInvalidated = { packageName, userSerial ->
                iconCache.invalidatePackage(packageName, userSerial)
            },
            scope = applicationScope,
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            iconCache.clear()
        }
    }
}
