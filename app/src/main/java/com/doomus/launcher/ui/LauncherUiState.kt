package com.doomus.launcher.ui

import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopGridConfig
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.DesktopOperations
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PanelOperations
import com.doomus.launcher.model.Placement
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
    val panelItems: List<Item> = emptyList(),
    val desktopItems: List<DesktopItem> = emptyList(),
    val desktopGrid: DesktopGridConfig = DesktopGridConfig(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val searchResults: List<AppInfo> = emptyList(),
    val activeTab: PanelTab = PanelTab.Apps,
    val openGroupRef: OpenGroupRef? = null,
) {
    val openGroupId: String?
        get() = (openGroupRef as? OpenGroupRef.PanelGroup)?.groupId

    val openGroup: Item.Group?
        get() = when (val ref = openGroupRef) {
            is OpenGroupRef.PanelGroup ->
                panelItems.firstOrNull { it is Item.Group && it.id == ref.groupId } as? Item.Group
            is OpenGroupRef.DesktopGroup ->
                (desktopItems.getOrNull(ref.desktopIndex) as? DesktopItem.Shortcut)?.item as? Item.Group
            null -> null
        }

    val isOpenGroupEditable: Boolean
        get() = openGroupRef is OpenGroupRef.PanelGroup
}

class LauncherController(
    private val appRepository: AppRepository,
    private val layoutRepository: LayoutRepository,
    private val scope: CoroutineScope,
    private val desktopGrid: DesktopGridConfig = DesktopGridConfig(),
) {
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val activeTab = MutableStateFlow(PanelTab.Apps)
    private val openGroupRef = MutableStateFlow<OpenGroupRef?>(null)

    private val panelControls = combine(
        searchQuery,
        isSearchActive,
        activeTab,
        openGroupRef,
    ) { query, searching, tab, groupRef ->
        PanelControlState(
            searchQuery = query,
            isSearchActive = searching,
            activeTab = tab,
            openGroupRef = groupRef,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        appRepository.apps,
        layoutRepository.layout,
        panelControls,
    ) { installedApps, layout, controls ->
        val appsByKey = installedApps.associateBy { it.key }
        val reconciledPanel = PanelOperations.reconcilePanelItems(
            persistedItems = layout.panelItems,
            installedApps = installedApps,
        )
        val reconciledDesktop = DesktopOperations.reconcileDesktopItems(
            desktopItems = layout.desktopItems,
            installedApps = installedApps,
        )
        val validGroupRef = when (val groupRef = controls.openGroupRef) {
            is OpenGroupRef.PanelGroup -> groupRef.takeIf { ref ->
                reconciledPanel.any { it is Item.Group && it.id == ref.groupId }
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
            panelItems = reconciledPanel,
            desktopItems = reconciledDesktop,
            desktopGrid = desktopGrid,
            searchQuery = controls.searchQuery,
            isSearchActive = controls.isSearchActive,
            searchResults = filtered,
            activeTab = controls.activeTab,
            openGroupRef = validGroupRef,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherUiState(desktopGrid = desktopGrid),
    )

    private data class PanelControlState(
        val searchQuery: String,
        val isSearchActive: Boolean,
        val activeTab: PanelTab,
        val openGroupRef: OpenGroupRef?,
    )

    fun launchApp(key: ComponentKey): Boolean = appRepository.launch(key)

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

    fun openGroup(groupId: String) {
        openGroupRef.value = OpenGroupRef.PanelGroup(groupId)
    }

    fun openDesktopGroup(desktopIndex: Int) {
        openGroupRef.value = OpenGroupRef.DesktopGroup(desktopIndex)
    }

    fun closeGroup() {
        openGroupRef.value = null
    }

    fun movePanelItem(fromIndex: Int, toIndex: Int) {
        mutatePanel { items -> PanelOperations.moveItem(items, fromIndex, toIndex) }
    }

    fun createGroup(draggedIndex: Int, targetIndex: Int) {
        mutatePanel { items -> PanelOperations.createGroup(items, draggedIndex, targetIndex) }
    }

    fun addAppToGroup(draggedIndex: Int, groupIndex: Int) {
        mutatePanel { items -> PanelOperations.addAppToGroup(items, draggedIndex, groupIndex) }
    }

    fun insertAppIntoGroup(groupId: String, appKey: ComponentKey, insertIndex: Int? = null) {
        mutatePanel { items ->
            PanelOperations.insertAppIntoGroup(items, groupId, appKey, insertIndex)
        }
    }

    fun reorderInGroup(groupId: String, fromIndex: Int, toIndex: Int) {
        mutatePanel { items ->
            PanelOperations.reorderInGroup(items, groupId, fromIndex, toIndex)
        }
    }

    fun removeAppFromGroup(
        groupId: String,
        appKey: ComponentKey,
        insertAtPanelIndex: Int? = null,
    ) {
        mutatePanel { items ->
            PanelOperations.removeAppFromGroup(items, groupId, appKey, insertAtPanelIndex)
        }
    }

    fun moveAppFromGroupToNewGroup(
        sourceGroupId: String,
        appKey: ComponentKey,
        targetAppKey: ComponentKey,
    ) {
        mutatePanel { items ->
            val afterRemoval = PanelOperations.removeAppFromGroup(items, sourceGroupId, appKey)
            val draggedIdx = afterRemoval.indexOfFirst { it is Item.App && it.key == appKey }
            val targetIdx = afterRemoval.indexOfFirst { it is Item.App && it.key == targetAppKey }
            if (draggedIdx != -1 && targetIdx != -1) {
                PanelOperations.createGroup(afterRemoval, draggedIdx, targetIdx)
            } else {
                afterRemoval
            }
        }
    }

    fun moveAppBetweenGroups(
        sourceGroupId: String,
        appKey: ComponentKey,
        targetGroupId: String,
        insertIndex: Int? = null,
    ) {
        if (sourceGroupId == targetGroupId) return
        mutatePanel { items ->
            val afterRemoval = PanelOperations.removeAppFromGroup(items, sourceGroupId, appKey)
            PanelOperations.insertAppIntoGroup(afterRemoval, targetGroupId, appKey, insertIndex)
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        mutatePanel { items -> PanelOperations.renameGroup(items, groupId, newName) }
    }

    fun addDesktopShortcut(item: Item, desiredPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.addShortcut(items, item, desiredPlacement, desktopGrid)
        }
    }

    fun moveDesktopItem(index: Int, desiredPlacement: Placement) {
        mutateDesktop { items ->
            DesktopOperations.moveItem(items, index, desiredPlacement, desktopGrid)
        }
    }

    fun removeDesktopItem(index: Int) {
        mutateDesktop { items ->
            DesktopOperations.removeItem(items, index)
        }
    }

    private fun mutatePanel(transform: (List<Item>) -> List<Item>) {
        val currentReconciled = uiState.value.panelItems
        val updated = transform(currentReconciled)
        if (updated == currentReconciled) return
        scope.launch {
            layoutRepository.setPanelItems(updated)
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
