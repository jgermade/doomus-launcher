package com.doomus.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.doomus.launcher.model.ComponentKey
import kotlin.math.roundToInt

class LauncherIconLoader(
    context: Context,
    private val iconSizeDp: Int = DEFAULT_ICON_SIZE_DP,
) : IconLoader<ImageBitmap> {

    private val launcherApps: LauncherApps =
        context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager =
        context.getSystemService(UserManager::class.java)

    override fun load(key: ComponentKey, densityDpi: Int): ImageBitmap? {
        return try {
            val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return null
            val targetComponent = key.toComponentName()
            val activityInfo = launcherApps
                .getActivityList(key.packageName, profile)
                .firstOrNull { it.componentName == targetComponent }
                ?: return null

            val drawable = activityInfo.getBadgedIcon(densityDpi)
            val sizePx = ((iconSizeDp * (densityDpi / 160f)).roundToInt()).coerceAtLeast(48)
            drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val DEFAULT_ICON_SIZE_DP = 56
    }
}
