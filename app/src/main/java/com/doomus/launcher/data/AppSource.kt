package com.doomus.launcher.data

import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.flow.Flow

sealed interface PackageChangeEvent {
    data class Added(val packageName: String, val userSerial: Long) : PackageChangeEvent
    data class Changed(val packageName: String, val userSerial: Long) : PackageChangeEvent
    data class Removed(val packageName: String, val userSerial: Long) : PackageChangeEvent
    data class PackagesAvailable(val packageNames: List<String>, val userSerial: Long) : PackageChangeEvent
    data class PackagesUnavailable(val packageNames: List<String>, val userSerial: Long) : PackageChangeEvent
}

interface AppSource {
    val personalUserSerial: Long
        get() = 0L

    fun loadAllApps(): List<AppInfo>
    fun loadAppsForPackage(packageName: String, userSerial: Long): List<AppInfo>
    fun launchApp(key: ComponentKey): Boolean
    fun observePackageChanges(): Flow<PackageChangeEvent>

    fun openAppInfo(key: ComponentKey): Boolean = false
    fun canUninstall(key: ComponentKey): Boolean = false
    fun uninstallApp(key: ComponentKey): Boolean = false
    fun loadAppShortcuts(key: ComponentKey, maxCount: Int = 4): List<AppShortcutItem> = emptyList()
    fun launchAppShortcut(shortcut: AppShortcutItem): Boolean = false
}
