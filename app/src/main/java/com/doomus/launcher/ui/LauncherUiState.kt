package com.doomus.launcher.ui

import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.PanelOperations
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

data class LauncherUiState(
    val appsByKey: Map<ComponentKey, AppInfo> = emptyMap(),
    val panelItems: List<Item> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<AppInfo> = emptyList(),
    val activeTab: PanelTab = PanelTab.Apps,
    val openGroupId: String? = null,
) {
    val openGroup: Item.Group?
        get() = openGroupId?.let { id ->
            panelItems.firstOrNull { it is Item.Group && it.id == id } as? Item.Group
        }
}

class LauncherController(
    private val appRepository: AppRepository,
    private val layoutRepository: LayoutRepository,
    private val scope: CoroutineScope,
) {
    private val searchQuery = MutableStateFlow("")
    private val activeTab = MutableStateFlow(PanelTab.Apps)
    private val openGroupId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LauncherUiState> = combine(
        appRepository.apps,
        layoutRepository.layout,
        searchQuery,
        activeTab,
        openGroupId,
    ) { installedApps, layout, query, tab, groupId ->
        val appsByKey = installedApps.associateBy { it.key }
        val reconciledPanel = PanelOperations.reconcilePanelItems(
            persistedItems = layout.panelItems,
            installedApps = installedApps,
        )
        val validOpenGroupId = groupId?.takeIf { id ->
            reconciledPanel.any { it is Item.Group && it.id == id }
        }
        val filtered = if (query.isBlank()) {
            emptyList()
        } else {
            PanelOperations.filterApps(installedApps, query)
        }
        LauncherUiState(
            appsByKey = appsByKey,
            panelItems = reconciledPanel,
            searchQuery = query,
            searchResults = filtered,
            activeTab = tab,
            openGroupId = validOpenGroupId,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherUiState(),
    )

    fun launchApp(key: ComponentKey): Boolean = appRepository.launch(key)

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTab(tab: PanelTab) {
        activeTab.value = tab
        if (tab != PanelTab.Apps) {
            openGroupId.value = null
        }
    }

    fun openGroup(groupId: String) {
        openGroupId.value = groupId
    }

    fun closeGroup() {
        openGroupId.value = null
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

    private fun mutatePanel(transform: (List<Item>) -> List<Item>) {
        val currentReconciled = uiState.value.panelItems
        val updated = transform(currentReconciled)
        if (updated == currentReconciled) return
        scope.launch {
            layoutRepository.setPanelItems(updated)
        }
    }
}
