package com.doomus.launcher.ui

import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.CustomIconSpec
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.DesktopOperations
import com.doomus.launcher.model.GeneralSettings
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.LayoutBackup
import com.doomus.launcher.model.PackageUserKey
import com.doomus.launcher.model.PanelOperations
import com.doomus.launcher.model.PinnedPanelOperations
import com.doomus.launcher.model.Placement
import com.doomus.launcher.model.ReconciledPanel
import com.doomus.launcher.model.WidgetBackupEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PanelTab {
    Apps,
    Widgets,
}

enum class AppProfileFilter {
    Personal,
    Work,
}

enum class PanelDetent {
    Closed,
    Half,
    Open,
}

sealed interface OpenGroupRef {
    data class PanelGroup(val groupId: String) : OpenGroupRef
    data class DesktopGroup(val desktopIndex: Int) : OpenGroupRef
}

data class LauncherUiState(
    val appsByKey: Map<ComponentKey, AppInfo> = emptyMap(),
    val pinnedRows: Int = LauncherLayout.DEFAULT_PINNED_ROWS,
    val pinnedSlots: List<Item?> = List(PinnedPanelOperations.DEFAULT_COLUMNS) { null },
    val drawerItems: List<Item> = emptyList(),
    val allDrawerItems: List<Item> = emptyList(),
    val hasWorkProfile: Boolean = false,
    val activeProfile: AppProfileFilter = AppProfileFilter.Personal,
    val desktopItems: List<DesktopItem> = emptyList(),
    val desktopGrid: DesktopGridConfig = DesktopGridConfig(),
    val general: GeneralSettings = GeneralSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val customIcons: Map<String, CustomIconSpec> = emptyMap(),
    val notificationCounts: Map<PackageUserKey, Int> = emptyMap(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val searchResults: List<AppInfo> = emptyList(),
    val activeTab: PanelTab = PanelTab.Apps,
    val openGroupRef: OpenGroupRef? = null,
) {
    val reconciledPanel: ReconciledPanel
        get() = ReconciledPanel(
            pinnedRows = pinnedRows,
            pinnedSlots = pinnedSlots,
            drawerItems = allDrawerItems,
        )

    val hasHalfDetent: Boolean
        get() = pinnedRows > LauncherLayout.MIN_PINNED_ROWS

    val openGroupId: String?
        get() = (openGroupRef as? OpenGroupRef.PanelGroup)?.groupId

    val openGroup: Item.Group?
        get() = when (val ref = openGroupRef) {
            is OpenGroupRef.PanelGroup -> PinnedPanelOperations.findGroup(reconciledPanel, ref.groupId)
            is OpenGroupRef.DesktopGroup ->
                (desktopItems.getOrNull(ref.desktopIndex) as? DesktopItem.Shortcut)?.item as? Item.Group
            null -> null
        }

    val isOpenGroupEditable: Boolean
        get() = openGroupRef is OpenGroupRef.PanelGroup

    fun hasNotification(item: Item): Boolean {
        if (!general.showNotificationDots || notificationCounts.isEmpty()) return false
        return when (item) {
            is Item.App ->
                (notificationCounts[PackageUserKey(item.key.packageName, item.key.userSerial)] ?: 0) > 0
            is Item.Group -> item.apps.any { key ->
                (notificationCounts[PackageUserKey(key.packageName, key.userSerial)] ?: 0) > 0
            }
        }
    }
}

class LauncherController(
    private val appRepository: AppRepository,
    private val layoutRepository: LayoutRepository,
    private val scope: CoroutineScope,
    initialDesktopGrid: DesktopGridConfig = DesktopGridConfig(),
    private val onWidgetDeleted: (Int) -> Unit = {},
    notificationCounts: StateFlow<Map<PackageUserKey, Int>> = MutableStateFlow(emptyMap()),
) {
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val activeTab = MutableStateFlow(PanelTab.Apps)
    private val activeProfile = MutableStateFlow(AppProfileFilter.Personal)
    private val openGroupRef = MutableStateFlow<OpenGroupRef?>(null)
    private val desktopGridFlow = MutableStateFlow(initialDesktopGrid)

    private val panelControls = combine(
        searchQuery,
        isSearchActive,
        activeTab,
        activeProfile,
        openGroupRef,
    ) { query, searching, tab, profile, groupRef ->
        PanelControlState(
            searchQuery = query,
            isSearchActive = searching,
            activeTab = tab,
            activeProfile = profile,
            openGroupRef = groupRef,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        appRepository.apps,
        layoutRepository.layout,
        panelControls,
        desktopGridFlow,
        notificationCounts,
    ) { installedApps, layout, controls, currentGrid, badges ->
        val personalSerial = appRepository.personalUserSerial
        val appsByKey = installedApps.associateBy { it.key }
        val hasWorkProfile = installedApps.any { it.key.userSerial != personalSerial }
        val effectiveProfile = if (hasWorkProfile) controls.activeProfile else AppProfileFilter.Personal
        val appearance = layout.appearance.clamped()
        val effectiveGrid = currentGrid.copy(columns = appearance.gridColumns)

        val reconciled = PinnedPanelOperations.reconcile(
            pinnedRows = layout.pinnedRows,
            pinnedSlots = layout.pinnedSlots,
            drawerGroups = layout.drawerGroups,
            installedApps = installedApps,
            columns = appearance.gridColumns,
            showPinnedInDrawer = layout.general.showPinnedInDrawer,
        )
        val visibleDrawerItems = if (!hasWorkProfile) {
            reconciled.drawerItems
        } else {
            reconciled.drawerItems.filter { item ->
                when (item) {
                    is Item.App -> when (effectiveProfile) {
                        AppProfileFilter.Personal -> item.key.userSerial == personalSerial
                        AppProfileFilter.Work -> item.key.userSerial != personalSerial
                    }

                    is Item.Group -> when (effectiveProfile) {
                        AppProfileFilter.Personal -> item.apps.any { it.userSerial == personalSerial }
                        AppProfileFilter.Work -> item.apps.any { it.userSerial != personalSerial }
                    }
                }
            }
        }
        val reconciledDesktop = DesktopOperations.reconcileDesktopItems(
            desktopItems = layout.desktopItems,
            installedApps = installedApps,
        )
        val validGroupRef = when (val groupRef = controls.openGroupRef) {
            is OpenGroupRef.PanelGroup -> groupRef.takeIf { ref ->
                PinnedPanelOperations.findGroup(reconciled, ref.groupId) != null
            }

            is OpenGroupRef.DesktopGroup -> groupRef.takeIf { ref ->
                (reconciledDesktop.getOrNull(ref.desktopIndex) as? DesktopItem.Shortcut)?.item is Item.Group
            }

            null -> null
        }
        val filtered = if (!controls.isSearchActive && controls.searchQuery.isBlank()) {
            emptyList()
        } else {
            PanelOperations.filterApps(installedApps, controls.searchQuery)
        }
        LauncherUiState(
            appsByKey = appsByKey,
            pinnedRows = reconciled.pinnedRows,
            pinnedSlots = reconciled.pinnedSlots,
            drawerItems = visibleDrawerItems,
            allDrawerItems = reconciled.drawerItems,
            hasWorkProfile = hasWorkProfile,
            activeProfile = effectiveProfile,
            desktopItems = reconciledDesktop,
            desktopGrid = effectiveGrid,
            general = layout.general,
            appearance = appearance,
            customIcons = layout.customIcons,
            notificationCounts = badges,
            searchQuery = controls.searchQuery,
            isSearchActive = controls.isSearchActive,
            searchResults = filtered,
            activeTab = controls.activeTab,
            openGroupRef = validGroupRef,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherUiState(desktopGrid = initialDesktopGrid),
    )

    private data class PanelControlState(
        val searchQuery: String,
        val isSearchActive: Boolean,
        val activeTab: PanelTab,
        val activeProfile: AppProfileFilter,
        val openGroupRef: OpenGroupRef?,
    )

    fun launchApp(key: ComponentKey): Boolean = appRepository.launch(key)

    fun openAppInfo(key: ComponentKey): Boolean = appRepository.openAppInfo(key)

    fun canUninstall(key: ComponentKey): Boolean = appRepository.canUninstall(key)

    fun uninstallApp(key: ComponentKey): Boolean = appRepository.uninstall(key)

    suspend fun loadAppShortcuts(key: ComponentKey): List<AppShortcutItem> =
        appRepository.loadShortcuts(key)

    fun launchAppShortcut(shortcut: AppShortcutItem): Boolean =
        appRepository.launchShortcut(shortcut)

    fun firstFreePinnedSlot(): Int? =
        uiState.value.pinnedSlots.indexOfFirst { it == null }.takeIf { it >= 0 }

    fun pinToFirstFreeSlot(item: Item): Boolean {
        val freeSlot = firstFreePinnedSlot() ?: return false
        pinDrawerItemToSlot(item, freeSlot)
        return true
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
        if (query.isNotEmpty()) {
            isSearchActive.value = true
            activeTab.value = PanelTab.Apps
        }
    }

    fun openSearch() {
        activeTab.value = PanelTab.Apps
        openGroupRef.value = null
        isSearchActive.value = true
    }

    fun closeSearch() {
        searchQuery.value = ""
        isSearchActive.value = false
    }

    fun selectTab(tab: PanelTab) {
        activeTab.value = tab
        isSearchActive.value = false
        searchQuery.value = ""
        if (tab != PanelTab.Apps) {
            openGroupRef.value = null
        }
    }

    fun toggleWorkProfile() {
        if (!uiState.value.hasWorkProfile) return
        activeTab.value = PanelTab.Apps
        isSearchActive.value = false
        searchQuery.value = ""
        openGroupRef.value = null
        activeProfile.value = when (activeProfile.value) {
            AppProfileFilter.Personal -> AppProfileFilter.Work
            AppProfileFilter.Work -> AppProfileFilter.Personal
        }
    }

    fun resetProfileToPersonal() {
        activeProfile.value = AppProfileFilter.Personal
    }

    fun openGroup(groupId: String) {
        openGroupRef.value = OpenGroupRef.PanelGroup(groupId)
    }

    fun openDesktopGroup(desktopIndex: Int) {
        openGroupRef.value = OpenGroupRef.DesktopGroup(desktopIndex)
    }

    fun closeGroup() {
        openGroupRef.value = null
    }

    fun setPinnedRows(newRows: Int) {
        val current = uiState.value.reconciledPanel
        val cols = uiState.value.appearance.gridColumns
        val (clampedRows, updated) = PinnedPanelOperations.resizePinnedRows(current, newRows, cols)
        if (clampedRows == current.pinnedRows &&
            updated.first == current.pinnedSlots &&
            updated.second == current.drawerGroups
        ) {
            return
        }
        persistPinned(clampedRows, updated.first, updated.second)
    }

    fun updateGeneralSettings(transform: (GeneralSettings) -> GeneralSettings) {
        val current = uiState.value.general
        val next = transform(current)
        if (next == current) return
        scope.launch {
            layoutRepository.setGeneralSettings(next)
        }
    }

    fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        val current = uiState.value.appearance
        val next = transform(current).clamped()
        if (next == current) return
        scope.launch {
            layoutRepository.setAppearance(next)
        }
    }

    fun resetAppearance() {
        updateAppearance { AppearanceSettings() }
    }

    fun setCustomIcon(key: ComponentKey, spec: CustomIconSpec?) {
        val storageKey = key.storageKey()
        if (uiState.value.customIcons[storageKey] == spec) return
        scope.launch {
            layoutRepository.setCustomIcon(storageKey, spec)
        }
    }

    fun exportLayoutJson(
        widgetProviderLookup: (appWidgetId: Int) -> ComponentKey? = { null },
    ): String {
        val state = uiState.value
        val snapshot = LauncherLayout(
            pinnedRows = state.pinnedRows,
            pinnedSlots = state.pinnedSlots,
            drawerGroups = state.reconciledPanel.drawerGroups,
            desktopItems = state.desktopItems,
            general = state.general,
            appearance = state.appearance,
            customIcons = state.customIcons,
        )
        return LayoutBackup.encode(snapshot, widgetProviderLookup)
    }

    suspend fun importLayoutJson(jsonText: String): Result<List<WidgetBackupEntry>> {
        val decoded = LayoutBackup.decodeBackup(jsonText)
        val restored = decoded.getOrElse { return Result.failure(it) }
        val existingWidgetIds = uiState.value.desktopItems
            .filterIsInstance<DesktopItem.Widget>()
            .map { it.appWidgetId }
        openGroupRef.value = null
        layoutRepository.replaceLayout(restored.layout)
        for (widgetId in existingWidgetIds) {
            onWidgetDeleted(widgetId)
        }
        return Result.success(restored.widgets)
    }

    suspend fun addRestoredDesktopWidget(appWidgetId: Int, desiredPlacement: Placement) {
        layoutRepository.appendDesktopWidget(
            appWidgetId = appWidgetId,
            desiredPlacement = desiredPlacement,
            desktopRows = desktopGridFlow.value.rows,
        )
    }

    fun moveOrSwapPinned(fromSlot: Int, toSlot: Int) {
        mutatePinned { panel -> PinnedPanelOperations.moveOrSwapPinned(panel, fromSlot, toSlot) }
    }

    fun pinDrawerItemToSlot(item: Item, targetSlot: Int) {
        mutatePinned { panel -> PinnedPanelOperations.pinDrawerItemToSlot(panel, item, targetSlot) }
    }

    fun unpinSlot(slotIndex: Int) {
        mutatePinned { panel -> PinnedPanelOperations.unpinSlot(panel, slotIndex) }
    }

    fun moveDrawerGroup(groupId: String, targetVisibleIndex: Int) {
        val visibleItems = uiState.value.drawerItems
        val allItems = uiState.value.allDrawerItems
        val resolvedTarget = if (visibleItems.size == allItems.size) {
            targetVisibleIndex
        } else {
            val anchorItem = visibleItems.getOrNull(targetVisibleIndex)
            if (anchorItem != null) {
                allItems.indexOf(anchorItem).takeIf { it >= 0 } ?: allItems.lastIndex
            } else {
                allItems.lastIndex
            }
        }
        mutatePinned { panel ->
            PinnedPanelOperations.moveDrawerGroup(panel, groupId, resolvedTarget)
        }
    }

    fun unpinSlotToDrawerIndex(slotIndex: Int, targetVisibleIndex: Int) {
        val visibleItems = uiState.value.drawerItems
        val allItems = uiState.value.allDrawerItems
        val resolvedTarget = if (visibleItems.size == allItems.size) {
            targetVisibleIndex
        } else {
            val anchorItem = visibleItems.getOrNull(targetVisibleIndex)
            if (anchorItem != null) {
                allItems.indexOf(anchorItem).takeIf { it >= 0 } ?: allItems.size
            } else {
                allItems.size
            }
        }
        mutatePinned { panel ->
            PinnedPanelOperations.unpinSlotToDrawerIndex(panel, slotIndex, resolvedTarget)
        }
    }

    fun groupIntoPinnedSlot(draggedApp: Item.App, fromPinnedSlot: Int?, targetSlot: Int) {
        mutatePinned { panel ->
            PinnedPanelOperations.groupIntoPinnedSlot(
                panel = panel,
                draggedApp = draggedApp,
                fromPinnedSlot = fromPinnedSlot,
                targetSlot = targetSlot,
            )
        }
    }

    fun groupIntoDrawerItem(draggedApp: Item.App, fromPinnedSlot: Int?, targetItem: Item) {
        mutatePinned { panel ->
            PinnedPanelOperations.groupIntoDrawerItem(
                panel = panel,
                draggedApp = draggedApp,
                fromPinnedSlot = fromPinnedSlot,
                targetItem = targetItem,
            )
        }
    }

    fun insertAppIntoGroup(
        groupId: String,
        appKey: ComponentKey,
        fromPinnedSlot: Int? = null,
        insertIndex: Int? = null,
    ) {
        mutatePinned { panel ->
            PinnedPanelOperations.insertAppIntoGroup(
                panel = panel,
                groupId = groupId,
                appKey = appKey,
                fromPinnedSlot = fromPinnedSlot,
                insertIndex = insertIndex,
            )
        }
    }

    fun reorderInGroup(groupId: String, fromIndex: Int, toIndex: Int) {
        mutatePinned { panel ->
            PinnedPanelOperations.reorderInGroup(panel, groupId, fromIndex, toIndex)
        }
    }

    fun removeAppFromGroup(
        groupId: String,
        appKey: ComponentKey,
        targetPinnedSlot: Int? = null,
    ) {
        mutatePinned { panel ->
            PinnedPanelOperations.removeAppFromGroup(panel, groupId, appKey, targetPinnedSlot)
        }
    }

    fun moveAppFromGroupToPinnedGroup(
        sourceGroupId: String,
        appKey: ComponentKey,
        targetPinnedSlot: Int,
    ) {
        mutatePinned { panel ->
            val (afterSlots, afterDrawerGroups) = PinnedPanelOperations.removeAppFromGroup(
                panel = panel,
                groupId = sourceGroupId,
                appKey = appKey,
                targetPinnedSlot = null,
            )
            val intermediate = ReconciledPanel(
                pinnedRows = panel.pinnedRows,
                pinnedSlots = afterSlots,
                drawerItems = afterDrawerGroups,
            )
            PinnedPanelOperations.groupIntoPinnedSlot(
                panel = intermediate,
                draggedApp = Item.App(appKey),
                fromPinnedSlot = null,
                targetSlot = targetPinnedSlot,
            )
        }
    }

    fun moveAppFromGroupToDrawerGroup(
        sourceGroupId: String,
        appKey: ComponentKey,
        targetItem: Item,
    ) {
        mutatePinned { panel ->
            val (afterSlots, afterDrawerGroups) = PinnedPanelOperations.removeAppFromGroup(
                panel = panel,
                groupId = sourceGroupId,
                appKey = appKey,
                targetPinnedSlot = null,
            )
            val intermediate = ReconciledPanel(
                pinnedRows = panel.pinnedRows,
                pinnedSlots = afterSlots,
                drawerItems = afterDrawerGroups,
            )
            PinnedPanelOperations.groupIntoDrawerItem(
                panel = intermediate,
                draggedApp = Item.App(appKey),
                fromPinnedSlot = null,
                targetItem = targetItem,
            )
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        mutatePinned { panel -> PinnedPanelOperations.renameGroup(panel, groupId, newName) }
    }

    fun setDesktopRows(rows: Int) {
        val clamped = rows.coerceAtLeast(4)
        val current = desktopGridFlow.value
        if (current.rows != clamped) {
            desktopGridFlow.value = current.copy(rows = clamped)
        }
    }

    fun addDesktopShortcut(item: Item, desiredPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.addShortcut(items, item, desiredPlacement, uiState.value.desktopGrid)
        }
    }

    fun addDesktopWidget(appWidgetId: Int, desiredPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.addWidget(items, appWidgetId, desiredPlacement, uiState.value.desktopGrid)
        }
    }

    fun moveDesktopItem(index: Int, desiredPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.moveItem(items, index, desiredPlacement, uiState.value.desktopGrid)
        }
    }

    fun resizeDesktopWidget(index: Int, newPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.resizeItem(items, index, newPlacement, uiState.value.desktopGrid)
        }
    }

    fun removeDesktopItem(index: Int) {
        val removed = uiState.value.desktopItems.getOrNull(index)
        mutateDesktop { items ->
            DesktopOperations.removeItem(items, index)
        }
        if (removed is DesktopItem.Widget) {
            onWidgetDeleted(removed.appWidgetId)
        }
    }

    fun removeDesktopWidgetById(appWidgetId: Int) {
        val index = uiState.value.desktopItems.indexOfFirst {
            it is DesktopItem.Widget && it.appWidgetId == appWidgetId
        }
        if (index >= 0) {
            removeDesktopItem(index)
        } else {
            onWidgetDeleted(appWidgetId)
        }
    }

    fun pruneInvalidWidgets(validWidgetIds: Set<Int>) {
        val current = uiState.value.desktopItems
        val invalidWidgets = current.filterIsInstance<DesktopItem.Widget>()
            .filter { it.appWidgetId !in validWidgetIds }
        if (invalidWidgets.isEmpty()) return

        val pruned = DesktopOperations.reconcileDesktopItems(
            desktopItems = current,
            installedApps = uiState.value.appsByKey.values.toList(),
            validWidgetIds = validWidgetIds,
        )
        scope.launch {
            layoutRepository.setDesktopItems(pruned)
        }
        for (widget in invalidWidgets) {
            onWidgetDeleted(widget.appWidgetId)
        }
    }

    private fun mutatePinned(
        transform: (ReconciledPanel) -> Pair<List<Item?>, List<Item.Group>>,
    ) {
        val current = uiState.value.reconciledPanel
        val (nextSlots, nextDrawerGroups) = transform(current)
        if (nextSlots == current.pinnedSlots && nextDrawerGroups == current.drawerGroups) return
        persistPinned(current.pinnedRows, nextSlots, nextDrawerGroups)
    }

    private fun persistPinned(
        pinnedRows: Int,
        pinnedSlots: List<Item?>,
        drawerGroups: List<Item.Group>,
    ) {
        scope.launch {
            layoutRepository.setPinnedLayout(
                pinnedRows = pinnedRows,
                pinnedSlots = pinnedSlots,
                drawerGroups = drawerGroups,
            )
        }
    }

    private fun mutateDesktop(transform: (List<DesktopItem>) -> List<DesktopItem>) {
        val currentReconciled = uiState.value.desktopItems
        val updated = transform(currentReconciled)
        if (updated == currentReconciled) return
        scope.launch {
            layoutRepository.setDesktopItems(updated)
        }
    }
}
