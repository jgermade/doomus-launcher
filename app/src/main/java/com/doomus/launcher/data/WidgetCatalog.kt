package com.doomus.launcher.data

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.util.LruCache
import android.view.ViewGroup
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.Placement
import com.doomus.launcher.model.WidgetBackupEntry
import com.doomus.launcher.model.WidgetResizeConstraints
import com.doomus.launcher.model.WidgetSizing
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WidgetProviderItem(
    val providerInfo: AppWidgetProviderInfo,
    val packageName: String,
    val userSerial: Long,
    val label: String,
    val description: String?,
    val defaultWidthCells: Int,
    val defaultHeightCells: Int,
    val resizeConstraints: WidgetResizeConstraints,
    val isReconfigurable: Boolean,
) {
    val stableId: String
        get() = "$userSerial/${providerInfo.provider.flattenToShortString()}"
}

data class AppWidgetGroup(
    val packageName: String,
    val userSerial: Long,
    val appLabel: String,
    val appKey: ComponentKey?,
    val widgets: List<WidgetProviderItem>,
    val isOwnApp: Boolean = false,
) {
    val stableId: String
        get() = "$userSerial/$packageName"
}

class WidgetHostController(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val userManager: UserManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager
    private val appWidgetHost = DoomusAppWidgetHost(context)

    private val cachedHostViews = mutableMapOf<Int, DoomusAppWidgetHostView>()
    private val previewCache = LruCache<String, ImageBitmap>(MAX_PREVIEW_ENTRIES)

    private var isListening = false
    private var pendingRequest: PendingWidgetRequest? = null
    private var pendingRestore: PendingWidgetRestore? = null

    private data class PendingWidgetRequest(
        val appWidgetId: Int,
        val providerInfo: AppWidgetProviderInfo,
        val placement: Placement,
        val isReconfigure: Boolean,
        val onCommitted: (appWidgetId: Int, placement: Placement) -> Unit,
        val onCancelled: (reason: String?) -> Unit,
    )

    private data class PendingWidgetRestore(
        val queue: ArrayDeque<WidgetBackupEntry>,
        val launchBindIntent: (Intent) -> Unit,
        val onWidgetRestored: (appWidgetId: Int, placement: Placement) -> Unit,
        val onFinished: (restoredCount: Int, skippedCount: Int) -> Unit,
        var restoredCount: Int = 0,
        var skippedCount: Int = 0,
    )

    fun startListening() {
        if (isListening) return
        runCatching {
            appWidgetHost.startListening()
            isListening = true
        }
    }

    fun stopListening() {
        if (!isListening) return
        runCatching {
            appWidgetHost.stopListening()
        }
        isListening = false
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun getWidgetProviderKey(appWidgetId: Int): ComponentKey? {
        val info = getProviderInfo(appWidgetId) ?: return null
        val serial = runCatching { userManager.getSerialNumberForUser(info.profile) }.getOrDefault(0L)
        return ComponentKey(
            packageName = info.provider.packageName,
            className = info.provider.className,
            userSerial = serial,
        )
    }

    fun findProviderInfo(
        providerPackage: String,
        providerClass: String,
        preferredUserSerial: Long,
    ): AppWidgetProviderInfo? {
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(emptyList())
        val orderedProfiles = profiles.sortedBy { profile ->
            val serial = runCatching { userManager.getSerialNumberForUser(profile) }.getOrDefault(-1L)
            if (serial == preferredUserSerial) 0 else 1
        }
        for (profile in orderedProfiles) {
            val providers = runCatching {
                appWidgetManager.getInstalledProvidersForProfile(profile)
            }.getOrDefault(emptyList())
            val match = providers.firstOrNull { info ->
                info.provider.packageName == providerPackage &&
                    info.provider.className == providerClass
            }
            if (match != null) return match
        }
        return null
    }

    fun validWidgetIds(candidateIds: Collection<Int>): Set<Int> {
        if (candidateIds.isEmpty()) return emptySet()
        return candidateIds.filterTo(hashSetOf()) { id ->
            getProviderInfo(id) != null
        }
    }

    fun isReconfigurable(appWidgetId: Int): Boolean {
        val info = getProviderInfo(appWidgetId) ?: return false
        if (info.configure == null) return false
        return (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
    }

    fun getResizeConstraints(
        appWidgetId: Int,
        grid: DesktopGridConfig,
    ): WidgetResizeConstraints {
        val info = getProviderInfo(appWidgetId)
            ?: return WidgetResizeConstraints(
                canResizeHorizontal = false,
                canResizeVertical = false,
            )
        return resolveConstraintsForProvider(info, grid)
    }

    fun getOrCreateHostView(appWidgetId: Int): DoomusAppWidgetHostView? {
        val info = getProviderInfo(appWidgetId) ?: return null
        val existing = cachedHostViews[appWidgetId]
        if (existing != null) {
            return existing
        }
        val created = runCatching {
            appWidgetHost.createView(context.applicationContext, appWidgetId, info)
                as? DoomusAppWidgetHostView
        }.getOrNull() ?: return null
        created.setAppWidget(appWidgetId, info)
        cachedHostViews[appWidgetId] = created
        return created
    }

    fun deleteWidget(appWidgetId: Int) {
        val removed = cachedHostViews.remove(appWidgetId)
        (removed?.parent as? ViewGroup)?.removeView(removed)
        runCatching {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        }
    }

    fun cleanupOrphanedWidgets(activeDesktopWidgetIds: Set<Int>) {
        val pendingId = pendingRequest?.appWidgetId
        val allocatedIds = runCatching { appWidgetHost.appWidgetIds }.getOrNull() ?: return
        for (id in allocatedIds) {
            if (id != pendingId && id !in activeDesktopWidgetIds) {
                deleteWidget(id)
            }
        }
    }

    fun clearPreviewCache() {
        previewCache.evictAll()
    }

    fun beginAddWidget(
        activity: Activity,
        providerInfo: AppWidgetProviderInfo,
        desiredPlacement: Placement,
        launchBindIntent: (Intent) -> Unit,
        onCommitted: (appWidgetId: Int, placement: Placement) -> Unit,
        onCancelled: (reason: String?) -> Unit,
    ) {
        pendingRestore = null
        startWidgetAddInternal(
            activity = activity,
            providerInfo = providerInfo,
            desiredPlacement = desiredPlacement,
            launchBindIntent = launchBindIntent,
            onCommitted = onCommitted,
            onCancelled = onCancelled,
        )
    }

    fun restoreWidgets(
        activity: Activity,
        entries: List<WidgetBackupEntry>,
        launchBindIntent: (Intent) -> Unit,
        onWidgetRestored: (appWidgetId: Int, placement: Placement) -> Unit,
        onFinished: (restoredCount: Int, skippedCount: Int) -> Unit,
    ) {
        cancelPendingRequest()
        pendingRestore = null
        if (entries.isEmpty()) {
            onFinished(0, 0)
            return
        }
        pendingRestore = PendingWidgetRestore(
            queue = ArrayDeque(entries),
            launchBindIntent = launchBindIntent,
            onWidgetRestored = onWidgetRestored,
            onFinished = onFinished,
        )
        processNextRestoreEntry(activity)
    }

    private fun processNextRestoreEntry(activity: Activity) {
        while (true) {
            val restore = pendingRestore ?: return
            if (restore.queue.isEmpty()) {
                pendingRestore = null
                restore.onFinished(restore.restoredCount, restore.skippedCount)
                return
            }
            val entry = restore.queue.removeFirst()
            val providerInfo = findProviderInfo(
                providerPackage = entry.providerPackage,
                providerClass = entry.providerClass,
                preferredUserSerial = entry.userSerial,
            )
            if (providerInfo == null) {
                restore.skippedCount++
                continue
            }

            var inSyncCall = true
            var completedSync = false
            startWidgetAddInternal(
                activity = activity,
                providerInfo = providerInfo,
                desiredPlacement = entry.placement,
                launchBindIntent = restore.launchBindIntent,
                onCommitted = { appWidgetId, placement ->
                    restore.restoredCount++
                    restore.onWidgetRestored(appWidgetId, placement)
                    if (inSyncCall) {
                        completedSync = true
                    } else {
                        processNextRestoreEntry(activity)
                    }
                },
                onCancelled = { _ ->
                    restore.skippedCount++
                    if (inSyncCall) {
                        completedSync = true
                    } else {
                        processNextRestoreEntry(activity)
                    }
                },
            )
            inSyncCall = false
            if (!completedSync) {
                // Waiting asynchronously for ACTION_APPWIDGET_BIND or configure activity result.
                return
            }
        }
    }

    private fun startWidgetAddInternal(
        activity: Activity,
        providerInfo: AppWidgetProviderInfo,
        desiredPlacement: Placement,
        launchBindIntent: (Intent) -> Unit,
        onCommitted: (appWidgetId: Int, placement: Placement) -> Unit,
        onCancelled: (reason: String?) -> Unit,
    ) {
        // Cancel any superseded pending allocation so no widget ID is ever leaked.
        cancelPendingRequest()

        val appWidgetId = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrElse {
            onCancelled(it.message)
            return
        }
        val request = PendingWidgetRequest(
            appWidgetId = appWidgetId,
            providerInfo = providerInfo,
            placement = desiredPlacement,
            isReconfigure = false,
            onCommitted = onCommitted,
            onCancelled = onCancelled,
        )

        val options = Bundle().apply {
            val minW = desiredPlacement.width * 70
            val minH = desiredPlacement.height * 70
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
        }

        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(
                appWidgetId,
                providerInfo.profile,
                providerInfo.provider,
                options,
            )
        }.getOrDefault(false)

        if (bound) {
            maybeConfigureOrCommit(activity, request)
        } else {
            pendingRequest = request
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, providerInfo.profile)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
            }
            try {
                launchBindIntent(bindIntent)
            } catch (e: ActivityNotFoundException) {
                pendingRequest = null
                deleteWidget(appWidgetId)
                onCancelled(e.message)
            } catch (e: SecurityException) {
                pendingRequest = null
                deleteWidget(appWidgetId)
                onCancelled(e.message)
            }
        }
    }

    fun handleBindResult(activity: Activity, resultOk: Boolean) {
        val request = pendingRequest ?: return
        pendingRequest = null
        if (!resultOk) {
            deleteWidget(request.appWidgetId)
            request.onCancelled(null)
            return
        }
        maybeConfigureOrCommit(activity, request)
    }

    fun handleConfigureResult(resultOk: Boolean) {
        val request = pendingRequest ?: return
        pendingRequest = null
        if (request.isReconfigure) {
            return
        }
        if (resultOk) {
            request.onCommitted(request.appWidgetId, request.placement)
        } else {
            deleteWidget(request.appWidgetId)
            request.onCancelled(null)
        }
    }

    fun reconfigureWidget(
        activity: Activity,
        appWidgetId: Int,
        onError: (String?) -> Unit = {},
    ) {
        val info = getProviderInfo(appWidgetId) ?: return
        if (info.configure == null) return
        cancelPendingRequest()
        pendingRequest = PendingWidgetRequest(
            appWidgetId = appWidgetId,
            providerInfo = info,
            placement = Placement(0, 0, 0, 1, 1),
            isReconfigure = true,
            onCommitted = { _, _ -> },
            onCancelled = onError,
        )
        try {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                appWidgetId,
                0,
                REQUEST_CODE_CONFIGURE_WIDGET,
                null,
            )
        } catch (e: Exception) {
            pendingRequest = null
            onError(e.message)
        }
    }

    private fun maybeConfigureOrCommit(
        activity: Activity,
        request: PendingWidgetRequest,
    ) {
        val info = request.providerInfo
        val hasConfigure = info.configure != null
        val configOptional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0

        if (!hasConfigure || configOptional) {
            request.onCommitted(request.appWidgetId, request.placement)
            return
        }

        pendingRequest = request
        try {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                request.appWidgetId,
                0,
                REQUEST_CODE_CONFIGURE_WIDGET,
                null,
            )
        } catch (e: Exception) {
            pendingRequest = null
            deleteWidget(request.appWidgetId)
            request.onCancelled(e.message)
        }
    }

    private fun cancelPendingRequest() {
        val active = pendingRequest ?: return
        pendingRequest = null
        if (!active.isReconfigure) {
            deleteWidget(active.appWidgetId)
        }
    }

    suspend fun loadAvailableWidgets(
        appsByKey: Map<ComponentKey, AppInfo>,
        grid: DesktopGridConfig,
    ): List<AppWidgetGroup> = withContext(ioDispatcher) {
        val pm = context.packageManager
        val appByPkgAndSerial = appsByKey.values.groupBy { it.key.userSerial to it.key.packageName }
        val grouped = linkedMapOf<Pair<Long, String>, MutableList<WidgetProviderItem>>()

        for (profile in userManager.userProfiles) {
            val serial = userManager.getSerialNumberForUser(profile)
            val providers = runCatching {
                appWidgetManager.getInstalledProvidersForProfile(profile)
            }.getOrDefault(emptyList())

            for (info in providers) {
                if ((info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0) {
                    continue
                }
                val pkg = info.provider.packageName
                val label = runCatching { info.loadLabel(pm) }.getOrNull().orEmpty().ifBlank {
                    info.provider.shortClassName.substringAfterLast('.')
                }
                val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { info.loadDescription(context)?.toString() }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                val targetW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info.targetCellWidth else 0
                val targetH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info.targetCellHeight else 0
                val (defaultW, defaultH) = WidgetSizing.defaultSpan(
                    minWidthDp = info.minWidth,
                    minHeightDp = info.minHeight,
                    targetCellWidth = targetW,
                    targetCellHeight = targetH,
                    grid = grid,
                )
                val constraints = resolveConstraintsForProvider(info, grid)
                val reconfigurable = info.configure != null &&
                    (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0

                val item = WidgetProviderItem(
                    providerInfo = info,
                    packageName = pkg,
                    userSerial = serial,
                    label = label,
                    description = description,
                    defaultWidthCells = defaultW,
                    defaultHeightCells = defaultH,
                    resizeConstraints = constraints,
                    isReconfigurable = reconfigurable,
                )
                grouped.getOrPut(serial to pkg) { mutableListOf() }.add(item)
            }
        }

        val ownPkg = context.packageName
        grouped.map { (key, widgets) ->
            val (serial, pkg) = key
            val matchingApp = appByPkgAndSerial[key]?.firstOrNull()
            val appLabel = matchingApp?.label ?: runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)

            AppWidgetGroup(
                packageName = pkg,
                userSerial = serial,
                appLabel = appLabel,
                appKey = matchingApp?.key,
                widgets = widgets.sortedBy { it.label.lowercase() },
                isOwnApp = pkg == ownPkg,
            )
        }.sortedWith(
            compareByDescending<AppWidgetGroup> { it.isOwnApp }
                .thenBy { it.appLabel.lowercase() }
                .thenBy { it.userSerial },
        )
    }

    suspend fun loadPreviewBitmap(
        item: WidgetProviderItem,
        densityDpi: Int,
    ): ImageBitmap? {
        previewCache.get(item.stableId)?.let { return it }
        val loaded = withContext(ioDispatcher) {
            val drawable = runCatching {
                item.providerInfo.loadPreviewImage(context, densityDpi)
                    ?: item.providerInfo.loadIcon(context, densityDpi)
            }.getOrNull() ?: return@withContext null

            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: 160
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: 160
            val maxDim = max(intrinsicW, intrinsicH)
            val scale = if (maxDim > MAX_PREVIEW_PX) MAX_PREVIEW_PX.toFloat() / maxDim else 1f
            val targetW = (intrinsicW * scale).roundToInt().coerceAtLeast(1)
            val targetH = (intrinsicH * scale).roundToInt().coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetW, targetH)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        }
        if (loaded != null) {
            previewCache.put(item.stableId, loaded)
        }
        return loaded
    }

    private fun resolveConstraintsForProvider(
        info: AppWidgetProviderInfo,
        grid: DesktopGridConfig,
    ): WidgetResizeConstraints {
        val canH = (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
        val canV = (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0
        val maxResizeW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info.maxResizeWidth else 0
        val maxResizeH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) info.maxResizeHeight else 0
        return WidgetSizing.resolveConstraints(
            minWidthDp = info.minWidth,
            minHeightDp = info.minHeight,
            minResizeWidthDp = info.minResizeWidth,
            minResizeHeightDp = info.minResizeHeight,
            maxResizeWidthDp = maxResizeW,
            maxResizeHeightDp = maxResizeH,
            canResizeHorizontal = canH,
            canResizeVertical = canV,
            grid = grid,
        )
    }

    companion object {
        const val REQUEST_CODE_CONFIGURE_WIDGET = 3001
        private const val MAX_PREVIEW_ENTRIES = 48
        private const val MAX_PREVIEW_PX = 360
    }
}
