package com.doomus.launcher.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class LauncherAppsSource(
    private val context: Context,
) : AppSource {

    private val launcherApps: LauncherApps =
        context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager =
        context.getSystemService(UserManager::class.java)
    private val mainHandler: Handler = Handler(Looper.getMainLooper())
    private val selfPackageName: String = context.packageName

    override val personalUserSerial: Long =
        userManager.getSerialNumberForUser(Process.myUserHandle())

    override fun loadAllApps(): List<AppInfo> {
        val result = mutableListOf<AppInfo>()
        for (profile in launcherApps.profiles) {
            val serial = userManager.getSerialNumberForUser(profile)
            val activities = try {
                launcherApps.getActivityList(null, profile)
            } catch (_: SecurityException) {
                emptyList()
            } catch (_: RuntimeException) {
                emptyList()
            }
            for (activity in activities) {
                if (activity.componentName.packageName == selfPackageName) continue
                result += activity.toAppInfo(serial)
            }
        }
        return result
    }

    override fun loadAppsForPackage(packageName: String, userSerial: Long): List<AppInfo> {
        if (packageName == selfPackageName) return emptyList()
        val profile = userManager.getUserForSerialNumber(userSerial) ?: return emptyList()
        return try {
            launcherApps.getActivityList(packageName, profile)
                .map { it.toAppInfo(userSerial) }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    override fun launchApp(key: ComponentKey): Boolean {
        val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        return try {
            launcherApps.startMainActivity(
                key.toComponentName(),
                profile,
                null,
                null,
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    override fun openAppInfo(key: ComponentKey): Boolean {
        val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        return try {
            launcherApps.startAppDetailsActivity(
                key.toComponentName(),
                profile,
                null,
                null,
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    override fun canUninstall(key: ComponentKey): Boolean {
        if (key.packageName == selfPackageName) return false
        val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        return try {
            val appInfo = launcherApps.getApplicationInfo(key.packageName, 0, profile)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            !isSystem || isUpdatedSystem
        } catch (_: Exception) {
            false
        }
    }

    override fun uninstallApp(key: ComponentKey): Boolean {
        if (!canUninstall(key)) return false
        val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", key.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_USER, profile)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    override fun loadAppShortcuts(key: ComponentKey, maxCount: Int): List<AppShortcutItem> {
        if (maxCount <= 0) return emptyList()
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return emptyList()
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(key.packageName)
            setActivity(key.toComponentName())
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
            )
        }
        return try {
            launcherApps.getShortcuts(query, profile)
                .orEmpty()
                .filter { it.isEnabled }
                .sortedBy { it.rank }
                .take(maxCount)
                .mapNotNull { info ->
                    val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim()
                    if (label.isNullOrEmpty()) null
                    else AppShortcutItem(
                        id = info.id,
                        packageName = info.`package`,
                        userSerial = key.userSerial,
                        label = label,
                    )
                }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    override fun launchAppShortcut(shortcut: AppShortcutItem): Boolean {
        val profile = userManager.getUserForSerialNumber(shortcut.userSerial) ?: return false
        return try {
            launcherApps.startShortcut(
                shortcut.packageName,
                shortcut.id,
                null,
                null,
                profile,
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    override fun observePackageChanges(): Flow<PackageChangeEvent> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(
                    PackageChangeEvent.Removed(
                        packageName = packageName,
                        userSerial = userManager.getSerialNumberForUser(user),
                    ),
                )
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                trySend(
                    PackageChangeEvent.Added(
                        packageName = packageName,
                        userSerial = userManager.getSerialNumberForUser(user),
                    ),
                )
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                trySend(
                    PackageChangeEvent.Changed(
                        packageName = packageName,
                        userSerial = userManager.getSerialNumberForUser(user),
                    ),
                )
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) {
                trySend(
                    PackageChangeEvent.PackagesAvailable(
                        packageNames = packageNames.toList(),
                        userSerial = userManager.getSerialNumberForUser(user),
                    ),
                )
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) {
                trySend(
                    PackageChangeEvent.PackagesUnavailable(
                        packageNames = packageNames.toList(),
                        userSerial = userManager.getSerialNumberForUser(user),
                    ),
                )
            }
        }

        // Explicitly bind the callback to the main Looper because observePackageChanges()
        // is collected on Dispatchers.IO where Looper.myLooper() is null.
        launcherApps.registerCallback(callback, mainHandler)
        awaitClose {
            try {
                launcherApps.unregisterCallback(callback)
            } catch (_: RuntimeException) {
                // Ignore if already unregistered during process teardown.
            }
        }
    }

    private fun LauncherActivityInfo.toAppInfo(userSerial: Long): AppInfo = AppInfo(
        key = componentName.toComponentKey(userSerial),
        label = label?.toString()?.ifBlank { componentName.packageName }
            ?: componentName.packageName,
    )
}
