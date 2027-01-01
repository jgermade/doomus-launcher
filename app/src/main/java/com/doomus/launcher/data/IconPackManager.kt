package com.doomus.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.doomus.launcher.model.AppFilterIndex
import com.doomus.launcher.model.AppFilterParser
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.CustomIconSpec
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

data class IconPackInfo(
    val packageName: String,
    val label: String,
)

data class AppIconChoice(
    val label: String,
    val spec: CustomIconSpec?,
    val preview: ImageBitmap,
)

data class IconPackChoiceSection(
    val packPackage: String,
    val packLabel: String,
    val suggestedDrawables: List<String>,
    val allDrawables: List<String>,
)

data class AppIconChoices(
    val appChoices: List<AppIconChoice>,
    val packSections: List<IconPackChoiceSection>,
)

class IconPackManager(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Any()
    private val cachedPacks = mutableMapOf<String, LoadedIconPack>()
    private val drawableBitmapCache = LruCache<String, ImageBitmap>(MAX_PICKER_BITMAPS)

    @Volatile
    private var activeState: LoadedIconPack? = null

    private data class LoadedIconPack(
        val packageName: String,
        val resources: Resources,
        val index: AppFilterIndex,
        val sortedDrawables: List<String>,
    )

    val activePackPackage: String?
        get() = activeState?.packageName

    suspend fun loadInstalledIconPacks(): List<IconPackInfo> = withContext(ioDispatcher) {
        val pm = context.packageManager
        val discovered = linkedMapOf<String, IconPackInfo>()

        for (action in ICON_PACK_ACTIONS) {
            val intent = Intent(action)
            val resolved = runCatching {
                pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in discovered) continue
                val label = runCatching {
                    info.loadLabel(pm).toString().trim()
                }.getOrNull().orEmpty().ifBlank { pkg }
                discovered[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }

        discovered.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadPackPreviewIcon(
        packageName: String,
        sizePx: Int = 96,
    ): ImageBitmap? = withContext(ioDispatcher) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
        }.getOrNull()
    }

    /**
     * Switches the active icon pack off the main thread and returns true if the active pack changed.
     */
    suspend fun setActivePack(packageName: String?): Boolean = withContext(ioDispatcher) {
        val normalized = packageName?.takeIf { it.isNotBlank() }
        if (normalized == activeState?.packageName) {
            return@withContext false
        }
        if (normalized == null) {
            synchronized(lock) { activeState = null }
            return@withContext true
        }

        val loaded = getOrLoadPack(normalized)
        synchronized(lock) {
            activeState = loaded
        }
        true
    }

    fun loadIconDrawable(key: ComponentKey, densityDpi: Int): Drawable? {
        val state = activeState ?: return null
        val drawableName = state.index.resolveDrawableName(key) ?: return null
        return loadDrawableFromPack(state, drawableName, densityDpi)
    }

    fun loadSpecificDrawable(
        packPackage: String,
        drawableName: String,
        densityDpi: Int,
    ): Drawable? {
        val pack = getOrLoadPack(packPackage) ?: return null
        return loadDrawableFromPack(pack, drawableName, densityDpi)
    }

    suspend fun loadPackDrawableBitmap(
        packPackage: String,
        drawableName: String,
        sizePx: Int = 112,
    ): ImageBitmap? {
        val cacheKey = "$packPackage/$drawableName@$sizePx"
        drawableBitmapCache.get(cacheKey)?.let { return it }
        return withContext(ioDispatcher) {
            val pack = getOrLoadPack(packPackage) ?: return@withContext null
            val drawable = loadDrawableFromPack(
                pack = pack,
                drawableName = drawableName,
                densityDpi = context.resources.displayMetrics.densityDpi,
            ) ?: return@withContext null
            val bitmap = runCatching {
                drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
            }.getOrNull() ?: return@withContext null
            drawableBitmapCache.put(cacheKey, bitmap)
            bitmap
        }
    }

    suspend fun loadIconChoicesForApp(
        key: ComponentKey,
        defaultLabel: String,
        originalLabel: String,
        monochromeLabel: String,
        altLabelPrefix: String,
        accentColorArgb: Int,
        densityDpi: Int,
    ): AppIconChoices = withContext(ioDispatcher) {
        val sizePx = ((56 * (densityDpi / 160f)).roundToInt()).coerceAtLeast(64)
        val appChoices = mutableListOf<AppIconChoice>()

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)
        val profile = userManager.getUserForSerialNumber(key.userSerial)
        val targetComponent = key.toComponentName()
        val activityInfo = if (profile != null) {
            runCatching {
                launcherApps.getActivityList(key.packageName, profile)
                    .firstOrNull { it.componentName == targetComponent }
            }.getOrNull()
        } else {
            null
        }
        val systemDrawable = activityInfo?.getBadgedIcon(densityDpi)
        val systemBitmap = systemDrawable?.let {
            runCatching { it.toBitmap(width = sizePx, height = sizePx).asImageBitmap() }.getOrNull()
        }

        // 1. Default (global pack if active, otherwise system)
        val activePackDrawable = loadIconDrawable(key, densityDpi)
        val defaultBitmap = activePackDrawable?.let {
            runCatching { it.toBitmap(width = sizePx, height = sizePx).asImageBitmap() }.getOrNull()
        } ?: systemBitmap
        if (defaultBitmap != null) {
            appChoices += AppIconChoice(
                label = defaultLabel,
                spec = null,
                preview = defaultBitmap,
            )
        }

        // 2. Original system icon (useful when a global icon pack is active)
        if (activePackDrawable != null && systemBitmap != null) {
            appChoices += AppIconChoice(
                label = originalLabel,
                spec = CustomIconSpec.System,
                preview = systemBitmap,
            )
        }

        // 3. Monochrome themed icon (Android 13+ AdaptiveIconDrawable.monochrome)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val rawIcon = activityInfo?.getIcon(densityDpi)
            val mono = (rawIcon as? AdaptiveIconDrawable)?.monochrome
            if (mono != null) {
                appChoices += AppIconChoice(
                    label = monochromeLabel,
                    spec = CustomIconSpec.Monochrome,
                    preview = renderMonochromeIcon(mono, accentColorArgb, sizePx),
                )
            }
        }

        // 4. Alternate icons bundled inside the app's own APK (via <activity> / <activity-alias>)
        val seenResIds = hashSetOf<Int>()
        runCatching {
            val pm = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS
            @Suppress("DEPRECATION")
            val pkgInfo = pm.getPackageInfo(key.packageName, flags)
            val appResources = pm.getResourcesForApplication(key.packageName)

            val primaryIconRes = activityInfo?.applicationInfo?.icon ?: 0
            if (primaryIconRes != 0) seenResIds += primaryIconRes
            pkgInfo.activities?.firstOrNull { it.name == key.className }?.icon?.let {
                if (it != 0) seenResIds += it
            }

            var altCount = 0
            val candidateResIds = linkedSetOf<Int>()
            pkgInfo.activities?.forEach { act ->
                if (act.icon != 0 && act.icon !in seenResIds) {
                    candidateResIds += act.icon
                }
            }
            for (resId in candidateResIds) {
                val resName = runCatching { appResources.getResourceName(resId) }.getOrNull()
                    ?: continue
                val drawable = runCatching {
                    appResources.getDrawableForDensity(resId, densityDpi, null)
                }.getOrNull() ?: continue
                val bitmap = runCatching {
                    drawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
                }.getOrNull() ?: continue
                altCount++
                appChoices += AppIconChoice(
                    label = "$altLabelPrefix $altCount",
                    spec = CustomIconSpec.AppResource(resName),
                    preview = bitmap,
                )
                if (altCount >= MAX_APP_ALT_ICONS) break
            }
        }

        // 5. All installed icon packs (with matching/suggested drawables for this app pinned first)
        val installedPacks = loadInstalledIconPacks()
        val packSections = installedPacks.mapNotNull { packInfo ->
            val loaded = getOrLoadPack(packInfo.packageName) ?: return@mapNotNull null
            if (loaded.sortedDrawables.isEmpty()) return@mapNotNull null

            val suggested = linkedSetOf<String>()
            loaded.index.resolveDrawableName(key)?.let { suggested += it }
            // Also find variant names sharing the same prefix (e.g. whatsapp_alt, whatsapp_2)
            val basePrefix = suggested.firstOrNull()?.substringBefore('_')
                ?.takeIf { it.length >= 3 }
                ?: key.packageName.substringAfterLast('.').lowercase().takeIf { it.length >= 3 }
            if (basePrefix != null) {
                for (name in loaded.sortedDrawables) {
                    if (name == basePrefix ||
                        name.startsWith("${basePrefix}_") ||
                        name.startsWith("${basePrefix}2")
                    ) {
                        suggested += name
                        if (suggested.size >= 12) break
                    }
                }
            }

            IconPackChoiceSection(
                packPackage = packInfo.packageName,
                packLabel = packInfo.label,
                suggestedDrawables = suggested.toList(),
                allDrawables = loaded.sortedDrawables,
            )
        }

        AppIconChoices(
            appChoices = appChoices,
            packSections = packSections,
        )
    }

    private fun getOrLoadPack(packPackage: String): LoadedIconPack? {
        synchronized(lock) {
            cachedPacks[packPackage]?.let { return it }
        }
        val loaded = loadPackResources(packPackage) ?: return null
        synchronized(lock) {
            cachedPacks[packPackage] = loaded
        }
        return loaded
    }

    private fun loadDrawableFromPack(
        pack: LoadedIconPack,
        drawableName: String,
        densityDpi: Int,
    ): Drawable? {
        val resId = pack.resources.getIdentifier(drawableName, "drawable", pack.packageName)
        if (resId == 0) return null
        return runCatching {
            pack.resources.getDrawableForDensity(resId, densityDpi, null)
        }.getOrNull()
    }

    private fun loadPackResources(packPackage: String): LoadedIconPack? {
        val packResources = runCatching {
            context.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return null

        val index = parseAppFilterFromXmlResource(packResources, packPackage)
            ?: parseAppFilterFromAssets(packResources)
            ?: AppFilterIndex()

        val uniqueDrawables = LinkedHashSet<String>().apply {
            addAll(index.byComponent.values)
            addAll(index.byPackage.values)
        }.sorted()

        return LoadedIconPack(
            packageName = packPackage,
            resources = packResources,
            index = index,
            sortedDrawables = uniqueDrawables,
        )
    }

    private fun parseAppFilterFromXmlResource(
        resources: Resources,
        packPackage: String,
    ): AppFilterIndex? {
        val resId = resources.getIdentifier("appfilter", "xml", packPackage)
        if (resId == 0) return null
        return runCatching {
            val byComponent = linkedMapOf<String, String>()
            val byPackage = linkedMapOf<String, String>()
            resources.getXml(resId).use { parser ->
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
                        val comp = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                        if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            parseComponentInfo(comp)?.let { (pkg, rawCls) ->
                                val fullCls = if (rawCls.startsWith('.')) pkg + rawCls else rawCls
                                byComponent.putIfAbsent("$pkg/$fullCls", drawable)
                                if (rawCls != fullCls) {
                                    byComponent.putIfAbsent("$pkg/$rawCls", drawable)
                                }
                                byPackage.putIfAbsent(pkg, drawable)
                            }
                        }
                    }
                    event = parser.next()
                }
            }
            AppFilterIndex(byComponent = byComponent, byPackage = byPackage)
        }.getOrNull()
    }

    private fun parseAppFilterFromAssets(resources: Resources): AppFilterIndex? = runCatching {
        resources.assets.open("appfilter.xml").bufferedReader().use { reader ->
            AppFilterParser.parse(reader.readText())
        }
    }.getOrNull()

    private fun parseComponentInfo(raw: String): Pair<String, String>? {
        val prefix = "ComponentInfo{"
        val start = raw.indexOf(prefix)
        val end = raw.lastIndexOf('}')
        if (start == -1 || end <= start + prefix.length) return null
        val inner = raw.substring(start + prefix.length, end)
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash >= inner.lastIndex) return null
        val pkg = inner.substring(0, slash).trim()
        val cls = inner.substring(slash + 1).trim()
        if (pkg.isEmpty() || cls.isEmpty()) return null
        return pkg to cls
    }

    companion object {
        private const val MAX_PICKER_BITMAPS = 240
        private const val MAX_APP_ALT_ICONS = 16

        private val ICON_PACK_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
        )

        fun renderMonochromeIcon(
            monochromeDrawable: Drawable,
            accentColorArgb: Int,
            sizePx: Int,
        ): ImageBitmap {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val radius = sizePx * 0.48f
            val bgColor = if (AppearanceSettings.isLightColor(accentColorArgb.toLong() and 0xFFFFFFFFL)) {
                (0x38000000 or (accentColorArgb and 0x00FFFFFF))
            } else {
                (0x2E000000 or (accentColorArgb and 0x00FFFFFF))
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, radius, bgPaint)

            val fg = monochromeDrawable.constantState?.newDrawable()?.mutate()
                ?: monochromeDrawable.mutate()
            val inset = (sizePx * 0.06f).roundToInt()
            fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            fg.colorFilter = PorterDuffColorFilter(
                0xFF000000.toInt() or (accentColorArgb and 0x00FFFFFF),
                PorterDuff.Mode.SRC_IN,
            )
            fg.draw(canvas)
            return bitmap.asImageBitmap()
        }
    }
}
