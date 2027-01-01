package com.doomus.launcher.data

import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AppRepository(
    private val appSource: AppSource,
    private val onPackageInvalidated: (packageName: String, userSerial: Long) -> Unit = { _, _ -> },
    scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val appsByKey = linkedMapOf<ComponentKey, AppInfo>()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    val personalUserSerial: Long
        get() = appSource.personalUserSerial

    init {
        scope.launch(ioDispatcher) {
            refresh()
            appSource.observePackageChanges().collect { event ->
                handlePackageChange(event)
            }
        }
    }

    suspend fun refresh() = withContext(ioDispatcher) {
        val loaded = appSource.loadAllApps()
        mutex.withLock {
            appsByKey.clear()
            for (app in loaded) {
                appsByKey[app.key] = app
            }
            publishLocked()
        }
    }

    fun launch(key: ComponentKey): Boolean = appSource.launchApp(key)

    fun openAppInfo(key: ComponentKey): Boolean = appSource.openAppInfo(key)

    fun canUninstall(key: ComponentKey): Boolean = appSource.canUninstall(key)

    fun uninstall(key: ComponentKey): Boolean = appSource.uninstallApp(key)

    suspend fun loadShortcuts(key: ComponentKey, maxCount: Int = 4): List<AppShortcutItem> =
        withContext(ioDispatcher) {
            appSource.loadAppShortcuts(key, maxCount)
        }

    fun launchShortcut(shortcut: AppShortcutItem): Boolean = appSource.launchAppShortcut(shortcut)

    private suspend fun handlePackageChange(event: PackageChangeEvent) {
        when (event) {
            is PackageChangeEvent.Added -> {
                replacePackage(event.packageName, event.userSerial)
            }

            is PackageChangeEvent.Changed -> {
                replacePackage(event.packageName, event.userSerial)
            }

            is PackageChangeEvent.Removed -> {
                removePackage(event.packageName, event.userSerial)
            }

            is PackageChangeEvent.PackagesAvailable -> {
                for (packageName in event.packageNames) {
                    replacePackage(packageName, event.userSerial)
                }
            }

            is PackageChangeEvent.PackagesUnavailable -> {
                for (packageName in event.packageNames) {
                    removePackage(packageName, event.userSerial)
                }
            }
        }
    }

    private suspend fun replacePackage(packageName: String, userSerial: Long) {
        val updated = appSource.loadAppsForPackage(packageName, userSerial)
        mutex.withLock {
            removePackageEntriesLocked(packageName, userSerial)
            for (app in updated) {
                appsByKey[app.key] = app
            }
            publishLocked()
        }
        onPackageInvalidated(packageName, userSerial)
    }

    private suspend fun removePackage(packageName: String, userSerial: Long) {
        mutex.withLock {
            removePackageEntriesLocked(packageName, userSerial)
            publishLocked()
        }
        onPackageInvalidated(packageName, userSerial)
    }

    private fun removePackageEntriesLocked(packageName: String, userSerial: Long) {
        val iterator = appsByKey.entries.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next().key
            if (key.packageName == packageName && key.userSerial == userSerial) {
                iterator.remove()
            }
        }
    }

    private fun publishLocked() {
        _apps.value = appsByKey.values.sortedWith(APP_COMPARATOR)
    }

    companion object {
        private val APP_COMPARATOR: Comparator<AppInfo> =
            compareBy<AppInfo, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
                .thenBy { it.key.packageName }
                .thenBy { it.key.className }
                .thenBy { it.key.userSerial }
    }
}
