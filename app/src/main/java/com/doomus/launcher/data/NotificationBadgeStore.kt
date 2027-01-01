package com.doomus.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.doomus.launcher.model.PackageUserKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory reactive store for active notification badge counts populated by
 * [DoomusNotificationListener].
 */
object NotificationBadgeStore {

    private val _counts = MutableStateFlow<Map<PackageUserKey, Int>>(emptyMap())
    val counts: StateFlow<Map<PackageUserKey, Int>> = _counts.asStateFlow()

    fun updateCounts(newCounts: Map<PackageUserKey, Int>) {
        _counts.value = newCounts
    }

    fun clear() {
        _counts.value = emptyMap()
    }

    fun isListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        val target = ComponentName(context, DoomusNotificationListener::class.java)
        val flatFull = target.flattenToString()
        val flatShort = target.flattenToShortString()
        return enabled.split(':').any { entry ->
            entry.equals(flatFull, ignoreCase = true) ||
                entry.equals(flatShort, ignoreCase = true)
        }
    }

    fun openListenerSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
