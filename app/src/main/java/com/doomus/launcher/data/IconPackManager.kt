package com.doomus.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.doomus.launcher.model.AppFilterIndex
import com.doomus.launcher.model.AppFilterParser
import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

data class IconPackInfo(
    val packageName: String,
    val label: String,
)

class IconPackManager(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Any()

    @Volatile
    private var activeState: LoadedIconPack? = null

    private data class LoadedIconPack(
        val packageName: String,
        val resources: Resources,
        val index: AppFilterIndex,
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

        val loaded = loadPackResources(normalized)
        synchronized(lock) {
            activeState = loaded
        }
        true
    }

    fun loadIconDrawable(key: ComponentKey, densityDpi: Int): Drawable? {
        val state = activeState ?: return null
        val drawableName = state.index.resolveDrawableName(key) ?: return null
        val resId = state.resources.getIdentifier(drawableName, "drawable", state.packageName)
        if (resId == 0) return null
        return runCatching {
            state.resources.getDrawableForDensity(resId, densityDpi, null)
        }.getOrNull()
    }

    private fun loadPackResources(packPackage: String): LoadedIconPack? {
        val packResources = runCatching {
            context.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return null

        val index = parseAppFilterFromXmlResource(packResources, packPackage)
            ?: parseAppFilterFromAssets(packResources)
            ?: AppFilterIndex()

        return LoadedIconPack(
            packageName = packPackage,
            resources = packResources,
            index = index,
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
        private val ICON_PACK_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
        )
    }
}
