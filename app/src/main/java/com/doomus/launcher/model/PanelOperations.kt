package com.doomus.launcher.model

import java.util.UUID

object PanelOperations {

    const val DEFAULT_GROUP_NAME = "Group"

    /**
     * Reconciles persisted [persistedItems] with currently [installedApps].
     * - Removes uninstalled apps.
     * - Dissolves groups that shrink to 1 remaining app into a standalone [Item.App].
     * - Drops empty groups and deduplicates any repeated keys.
     * - Appends newly installed apps at the end in the order provided by [installedApps].
     */
    fun reconcilePanelItems(
        persistedItems: List<Item>,
        installedApps: List<AppInfo>,
    ): List<Item> {
        val installedKeys = installedApps.mapTo(linkedSetOf()) { it.key }
        val seenKeys = hashSetOf<ComponentKey>()
        val result = mutableListOf<Item>()

        for (item in persistedItems) {
            when (item) {
                is Item.App -> {
                    if (item.key in installedKeys && seenKeys.add(item.key)) {
                        result += item
                    }
                }

                is Item.Group -> {
                    val validApps = item.apps.filter { key ->
                        key in installedKeys && seenKeys.add(key)
                    }
                    when (validApps.size) {
                        0 -> Unit
                        1 -> result += Item.App(validApps.first())
                        else -> result += item.copy(apps = validApps)
                    }
                }
            }
        }

        for (app in installedApps) {
            if (seenKeys.add(app.key)) {
                result += Item.App(app.key)
            }
        }

        return result
    }

    /**
     * Moves an item from [fromIndex] to [toIndex] in [items].
     */
    fun moveItem(
        items: List<Item>,
        fromIndex: Int,
        toIndex: Int,
    ): List<Item> {
        if (items.isEmpty()) return items
        if (fromIndex !in items.indices) return items
        val clampedTarget = toIndex.coerceIn(0, items.lastIndex)
        if (fromIndex == clampedTarget) return items

        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(clampedTarget, moved)
        return mutable
    }

    /**
     * Merges a dragged [Item.App] at [draggedIndex] onto another [Item.App] at [targetIndex],
     * creating an [Item.Group] at the target's resulting position.
     */
    fun createGroup(
        items: List<Item>,
        draggedIndex: Int,
        targetIndex: Int,
        groupId: String = UUID.randomUUID().toString(),
        defaultName: String = DEFAULT_GROUP_NAME,
    ): List<Item> {
        if (draggedIndex !in items.indices || targetIndex !in items.indices) return items
        if (draggedIndex == targetIndex) return items

        val dragged = items[draggedIndex] as? Item.App ?: return items
        val target = items[targetIndex] as? Item.App ?: return items
        if (dragged.key == target.key) return items

        val newGroup = Item.Group(
            id = groupId,
            name = defaultName,
            apps = listOf(target.key, dragged.key),
        )

        val mutable = items.toMutableList()
        mutable[targetIndex] = newGroup
        mutable.removeAt(draggedIndex)
        return mutable
    }

    /**
     * Moves a dragged [Item.App] at [draggedIndex] into an existing [Item.Group] at [groupIndex].
     */
    fun addAppToGroup(
        items: List<Item>,
        draggedIndex: Int,
        groupIndex: Int,
    ): List<Item> {
        if (draggedIndex !in items.indices || groupIndex !in items.indices) return items
        if (draggedIndex == groupIndex) return items

        val dragged = items[draggedIndex] as? Item.App ?: return items
        val group = items[groupIndex] as? Item.Group ?: return items

        val updatedApps = if (dragged.key in group.apps) group.apps else group.apps + dragged.key
        val mutable = items.toMutableList()
        mutable[groupIndex] = group.copy(apps = updatedApps)
        mutable.removeAt(draggedIndex)
        return mutable
    }

    /**
     * Inserts a standalone [appKey] into [groupId] at [insertIndex] (clamped), removing any
     * top-level [Item.App] matching [appKey] from [items] if present.
     */
    fun insertAppIntoGroup(
        items: List<Item>,
        groupId: String,
        appKey: ComponentKey,
        insertIndex: Int? = null,
    ): List<Item> {
        val groupIndex = items.indexOfFirst { it is Item.Group && it.id == groupId }
        if (groupIndex == -1) return items
        val group = items[groupIndex] as Item.Group

        val updatedApps = group.apps.filterNot { it == appKey }.toMutableList()
        val clampedPos = (insertIndex ?: updatedApps.size).coerceIn(0, updatedApps.size)
        updatedApps.add(clampedPos, appKey)

        val result = mutableListOf<Item>()
        for (item in items) {
            when {
                item is Item.App && item.key == appKey -> Unit
                item is Item.Group && item.id == groupId -> result += group.copy(apps = updatedApps)
                else -> result += item
            }
        }
        return result
    }

    /**
     * Reorders apps inside the group identified by [groupId].
     */
    fun reorderInGroup(
        items: List<Item>,
        groupId: String,
        fromIndex: Int,
        toIndex: Int,
    ): List<Item> {
        val groupIndex = items.indexOfFirst { it is Item.Group && it.id == groupId }
        if (groupIndex == -1) return items
        val group = items[groupIndex] as Item.Group
        if (fromIndex !in group.apps.indices) return items
        val clampedTarget = toIndex.coerceIn(0, group.apps.lastIndex)
        if (fromIndex == clampedTarget) return items

        val mutableApps = group.apps.toMutableList()
        val moved = mutableApps.removeAt(fromIndex)
        mutableApps.add(clampedTarget, moved)

        val mutableItems = items.toMutableList()
        mutableItems[groupIndex] = group.copy(apps = mutableApps)
        return mutableItems
    }

    /**
     * Removes [appKey] from [groupId] and places it back into the panel at [insertAtPanelIndex]
     * (defaults to immediately after the group). If only one app remains in the group,
     * the group automatically dissolves into that single [Item.App].
     */
    fun removeAppFromGroup(
        items: List<Item>,
        groupId: String,
        appKey: ComponentKey,
        insertAtPanelIndex: Int? = null,
    ): List<Item> {
        val groupIndex = items.indexOfFirst { it is Item.Group && it.id == groupId }
        if (groupIndex == -1) return items
        val group = items[groupIndex] as Item.Group
        if (appKey !in group.apps) return items

        val remaining = group.apps.filterNot { it == appKey }
        val mutable = items.toMutableList()

        when (remaining.size) {
            0 -> mutable.removeAt(groupIndex)
            1 -> mutable[groupIndex] = Item.App(remaining.first())
            else -> mutable[groupIndex] = group.copy(apps = remaining)
        }

        val defaultTarget = if (remaining.isEmpty()) groupIndex else groupIndex + 1
        val targetIndex = (insertAtPanelIndex ?: defaultTarget).coerceIn(0, mutable.size)
        mutable.add(targetIndex, Item.App(appKey))
        return mutable
    }

    /**
     * Renames [groupId] to [newName] (trimmed; falls back to [DEFAULT_GROUP_NAME] if blank).
     */
    fun renameGroup(
        items: List<Item>,
        groupId: String,
        newName: String,
    ): List<Item> {
        val groupIndex = items.indexOfFirst { it is Item.Group && it.id == groupId }
        if (groupIndex == -1) return items
        val group = items[groupIndex] as Item.Group
        val sanitized = newName.trim().ifEmpty { DEFAULT_GROUP_NAME }
        if (group.name == sanitized) return items

        val mutable = items.toMutableList()
        mutable[groupIndex] = group.copy(name = sanitized)
        return mutable
    }

    /**
     * Filters [installedApps] by [query], ranking label prefix matches first, then label
     * substring matches, then package name matches.
     */
    fun filterApps(
        installedApps: List<AppInfo>,
        query: String,
    ): List<AppInfo> {
        val normalized = query.trim()
        if (normalized.isEmpty()) return installedApps

        val prefixMatches = mutableListOf<AppInfo>()
        val containsMatches = mutableListOf<AppInfo>()
        val packageMatches = mutableListOf<AppInfo>()

        for (app in installedApps) {
            val packageSuffix = app.key.packageName.substringAfterLast('.')
            when {
                app.label.startsWith(normalized, ignoreCase = true) -> prefixMatches += app
                app.label.contains(normalized, ignoreCase = true) -> containsMatches += app
                packageSuffix.contains(normalized, ignoreCase = true) -> packageMatches += app
            }
        }

        return prefixMatches + containsMatches + packageMatches
    }
}
