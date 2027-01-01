package com.doomus.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.CustomIconSpec
import kotlin.math.roundToInt

class LauncherIconLoader(
    private val context: Context,
    private val iconPackManager: IconPackManager? = null,
    private val iconSizeDp: Int = DEFAULT_ICON_SIZE_DP,
) : IconLoader<ImageBitmap> {

    private val launcherApps: LauncherApps =
        context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager =
        context.getSystemService(UserManager::class.java)
    private val personalUserHandle = Process.myUserHandle()

    @Volatile
    var customIcons: Map<String, CustomIconSpec> = emptyMap()

    @Volatile
    var accentColorArgb: Int = AppearanceSettings.DEFAULT_ACCENT_COLOR.toInt()

    override fun load(key: ComponentKey, densityDpi: Int): ImageBitmap? {
        return try {
            val profile = userManager.getUserForSerialNumber(key.userSerial) ?: return null
            val sizePx = ((iconSizeDp * (densityDpi / 160f)).roundToInt()).coerceAtLeast(48)

            // 1. Honor per-app custom icon override when configured.
            when (val spec = customIcons[key.storageKey()]) {
                CustomIconSpec.System -> {
                    return loadSystemIconBitmap(key, profile, densityDpi, sizePx)
                }

                CustomIconSpec.Monochrome -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val targetComponent = key.toComponentName()
                        val activityInfo = launcherApps
                            .getActivityList(key.packageName, profile)
                            .firstOrNull { it.componentName == targetComponent }
                        val mono = (activityInfo?.getIcon(densityDpi) as? AdaptiveIconDrawable)?.monochrome
                        if (mono != null) {
                            return IconPackManager.renderMonochromeIcon(mono, accentColorArgb, sizePx)
                        }
                    }
                    return loadSystemIconBitmap(key, profile, densityDpi, sizePx)
                }

                is CustomIconSpec.AppResource -> {
                    val customDrawable = loadAppResourceDrawable(key.packageName, spec.resourceName, densityDpi)
                    if (customDrawable != null) {
                        return badgeAndRender(customDrawable, profile, sizePx)
                    }
                }

                is CustomIconSpec.IconPackDrawable -> {
                    val customDrawable = iconPackManager?.loadSpecificDrawable(
                        packPackage = spec.packPackage,
                        drawableName = spec.drawableName,
                        densityDpi = densityDpi,
                    )
                    if (customDrawable != null) {
                        return badgeAndRender(customDrawable, profile, sizePx)
                    }
                }

                null -> Unit
            }

            // 2. Otherwise prefer active global icon pack when available.
            val packDrawable = iconPackManager?.loadIconDrawable(key, densityDpi)
            if (packDrawable != null) {
                return badgeAndRender(packDrawable, profile, sizePx)
            }

            // 3. Default system launcher icon.
            loadSystemIconBitmap(key, profile, densityDpi, sizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadAppResourceDrawable(
        packageName: String,
        resourceName: String,
        densityDpi: Int,
    ): Drawable? = runCatching {
        val resources = context.packageManager.getResourcesForApplication(packageName)
        val resId = resources.getIdentifier(resourceName, null, packageName)
        if (resId == 0) return null
        resources.getDrawableForDensity(resId, densityDpi, null)
    }.getOrNull()

    private fun loadSystemIconBitmap(
        key: ComponentKey,
        profile: UserHandle,
        densityDpi: Int,
        sizePx: Int,
    ): ImageBitmap? {
        val targetComponent = key.toComponentName()
        val activityInfo = launcherApps
            .getActivityList(key.packageName, profile)
            .firstOrNull { it.componentName == targetComponent }
            ?: return null
        val drawable = activityInfo.getBadgedIcon(densityDpi)
        return drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
    }

    private fun badgeAndRender(
        drawable: Drawable,
        profile: UserHandle,
        sizePx: Int,
    ): ImageBitmap {
        val badged = if (profile != personalUserHandle) {
            runCatching {
                context.packageManager.getUserBadgedIcon(drawable, profile)
            }.getOrDefault(drawable)
        } else {
            drawable
        }
        return badged.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
    }

    companion object {
        const val DEFAULT_ICON_SIZE_DP = 56
    }
}
