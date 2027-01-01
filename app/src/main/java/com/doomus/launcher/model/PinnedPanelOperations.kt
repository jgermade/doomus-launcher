package com.doomus.launcher.model

import java.util.UUID

data class ReconciledPanel(
    val pinnedRows: Int,
    val pinnedSlots: List<Item?>,
    val drawerItems: List<Item>,
) {
    val drawerGroups: List<Item.Group>
        get() = drawerItems.filterIsInstance<Item.Group>()
}

object PinnedPanelOperations {

    const val DEFAULT_COLUMNS = 4
    const val DEFAULT_GROUP_NAME = PanelOperations.DEFAULT_GROUP_NAME

    /**
     * Reconciles persisted [pinnedRows], [pinnedSlots], and [drawerGroups] against live
     * [installedApps]:
     * - Empty (`null`) pinned slots are preserved in-place so the dock/pinned grid keeps user gaps.
     * - Uninstalled apps are pruned; 1-app groups dissolve in-place (into a standalone App in the
     *   same pinned slot, or back into the alphabetical drawer).
     * - When [showPinnedInDrawer] is false (default), enforces single-inventory so pinned apps are
     *   omitted from the alphabetical drawer below. When true, pinned apps remain visible below too.
     * - All drawer apps and groups are sorted alphabetically below the divider (groups stay anchored
     *   to their creation app slot).
     */
    fun reconcile(
        pinnedRows: Int,
        pinnedSlots: List<Item?>,
        drawerGroups: List<Item.Group>,
        installedApps: List<AppInfo>,
        columns: Int = DEFAULT_COLUMNS,
        showPinnedInDrawer: Boolean = false,
    ): ReconciledPanel {
        val clampedRows = pinnedRows.coerceIn(
            LauncherLayout.MIN_PINNED_ROWS,
            LauncherLayout.MAX_PINNED_ROWS,
        )
        val totalSlots = clampedRows * columns
        val appsByKey = installedApps.associateBy { it.key }
        val pinnedSeenKeys = hashSetOf<ComponentKey>()

        val reconciledPinned = MutableList<Item?>(totalSlots) { null }
        for (slotIndex in 0 until minOf(totalSlots, pinnedSlots.size)) {
            when (val item = pinnedSlots[slotIndex]) {
                null -> Unit
                is Item.App -> {
                    if (item.key in appsByKey && pinnedSeenKeys.add(item.key)) {
                        reconciledPinned[slotIndex] = item
                    }
                }

                is Item.Group -> {
                    val validApps = item.apps.filter { key ->
                        key in appsByKey && pinnedSeenKeys.add(key)
                    }
                    reconciledPinned[slotIndex] = when (validApps.size) {
                        0 -> null
                        1 -> Item.App(validApps.first())
                        else -> item.copy(apps = validApps)
                    }
                }
            }
        }

        val drawerSeenKeys = if (showPinnedInDrawer) {
            hashSetOf()
        } else {
            HashSet(pinnedSeenKeys)
        }

        val validDrawerGroups = mutableListOf<Item.Group>()
        for (group in drawerGroups) {
            val validApps = group.apps.filter { key ->
                key in appsByKey && drawerSeenKeys.add(key)
            }
            if (validApps.size >= 2) {
                val resolvedAnchor = group.anchorKey?.takeIf { it in validApps }
                validDrawerGroups += group.copy(
                    apps = validApps,
                    anchorKey = resolvedAnchor,
                )
            } else if (validApps.size == 1) {
                // Dissolve back into standalone alphabetical app below (unmark seen so it is added).
                drawerSeenKeys.remove(validApps.first())
            }
        }

        val standaloneDrawerApps = installedApps
            .filter { drawerSeenKeys.add(it.key) }
            .map { Item.App(it.key) }

        val drawerComparator = compareBy<Item, String>(String.CASE_INSENSITIVE_ORDER) { item ->
            when (item) {
                is Item.App -> appsByKey[item.key]?.label ?: item.key.packageName
                is Item.Group -> {
                    val anchor = item.anchorKey?.takeIf { it in appsByKey }
                        ?: item.apps.firstOrNull()
                    anchor?.let { appsByKey[it]?.label ?: it.packageName }
                        ?: item.name.ifBlank { item.id }
                }
            }
        }.thenBy { item ->
            when (item) {
                is Item.App -> item.key.packageName
                is Item.Group -> {
                    val anchor = item.anchorKey?.takeIf { it in appsByKey }
                        ?: item.apps.firstOrNull()
                    anchor?.packageName ?: item.id
                }
            }
        }

        val (positionedGroups, anchoredGroups) = validDrawerGroups.partition {
            it.drawerPosition != null
        }

        val sortedBase = (anchoredGroups + standaloneDrawerApps)
            .sortedWith(drawerComparator)
            .toMutableList()

        for (group in positionedGroups.sortedBy { it.drawerPosition }) {
            val targetIdx = (group.drawerPosition ?: sortedBase.size).coerceIn(0, sortedBase.size)
            sortedBase.add(targetIdx, group)
        }

        return ReconciledPanel(
            pinnedRows = clampedRows,
            pinnedSlots = reconciledPinned,
            drawerItems = sortedBase,
        )
    }

    /**
     * Resizes the pinned zone to [newRows] (clamped to 1..4).
     * Expanding pads with empty `null` slots; shrinking preserves any groups from trimmed rows
     * by moving them into [drawerGroups] while trimmed standalone apps return to A-Z below.
     */
    fun resizePinnedRows(
        panel: ReconciledPanel,
        newRows: Int,
        columns: Int = DEFAULT_COLUMNS,
    ): Pair<Int, Pair<List<Item?>, List<Item.Group>>> {
        val clamped = newRows.coerceIn(
            LauncherLayout.MIN_PINNED_ROWS,
            LauncherLayout.MAX_PINNED_ROWS,
        )
        val newSize = clamped * columns
        val currentSlots = panel.pinnedSlots
        val nextSlots = MutableList<Item?>(newSize) { idx ->
            currentSlots.getOrNull(idx)
        }
        val preservedDrawerGroups = panel.drawerGroups.toMutableList()
        if (currentSlots.size > newSize) {
            for (idx in newSize until currentSlots.size) {
                val dropped = currentSlots[idx]
                if (dropped is Item.Group && preservedDrawerGroups.none { it.id == dropped.id }) {
                    preservedDrawerGroups += dropped
                }
            }
        }
        return clamped to (nextSlots to preservedDrawerGroups)
    }

    /**
     * Moves or swaps a pinned item between [fromSlot] and [toSlot].
     * Empty slots stay empty where vacated.
     */
    fun moveOrSwapPinned(
        panel: ReconciledPanel,
        fromSlot: Int,
        toSlot: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        if (fromSlot !in slots.indices || toSlot !in slots.indices || fromSlot == toSlot) {
            return slots to panel.drawerGroups
        }
        val dragged = slots[fromSlot] ?: return slots to panel.drawerGroups
        val displaced = slots[toSlot]
        slots[toSlot] = dragged
        slots[fromSlot] = displaced
        return slots to panel.drawerGroups
    }

    /**
     * Places a drawer [item] into pinned [targetSlot]. If [targetSlot] is occupied, the displaced
     * item moves to the nearest empty pinned slot if one exists; otherwise it returns to the
     * alphabetical drawer below (preserving groups in [drawerGroups]).
     */
    fun pinDrawerItemToSlot(
        panel: ReconciledPanel,
        item: Item,
        targetSlot: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        if (targetSlot !in slots.indices) return slots to panel.drawerGroups

        val drawerGroups = panel.drawerGroups.toMutableList()
        if (item is Item.Group) {
            drawerGroups.removeAll { it.id == item.id }
        } else if (item is Item.App) {
            // Avoid duplicating an already-pinned app across two pinned slots when
            // showPinnedInDrawer allows dragging it again from the alphabetical list.
            for (i in slots.indices) {
                if (i != targetSlot && slots[i] == item) {
                    slots[i] = null
                }
            }
        }

        val displaced = slots[targetSlot]
        slots[targetSlot] = item

        if (displaced != null) {
            val nearestEmpty = slots.indices
                .filter { slots[it] == null }
                .minByOrNull { kotlin.math.abs(it - targetSlot) }
            if (nearestEmpty != null) {
                slots[nearestEmpty] = displaced
            } else if (displaced is Item.Group) {
                drawerGroups += displaced
            }
        }

        return slots to drawerGroups
    }

    /**
     * Moves an existing drawer group [groupId] to [targetDrawerIndex] inside the drawer list,
     * updating explicit [Item.Group.drawerPosition] values so the group remains at the user-chosen
     * slot across reconciliations.
     */
    fun moveDrawerGroup(
        panel: ReconciledPanel,
        groupId: String,
        targetDrawerIndex: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val items = panel.drawerItems.toMutableList()
        val fromIndex = items.indexOfFirst { it is Item.Group && it.id == groupId }
        if (fromIndex == -1) return panel.pinnedSlots to panel.drawerGroups

        val clampedTarget = targetDrawerIndex.coerceIn(0, items.lastIndex)
        if (fromIndex == clampedTarget) return panel.pinnedSlots to panel.drawerGroups

        val moved = (items.removeAt(fromIndex) as Item.Group)
        items.add(clampedTarget, moved)

        val updatedGroups = items.mapIndexedNotNull { idx, item ->
            if (item is Item.Group) {
                if (item.id == groupId || item.drawerPosition != null) {
                    item.copy(drawerPosition = idx)
                } else {
                    item
                }
            } else {
                null
            }
        }
        return panel.pinnedSlots to updatedGroups
    }

    /**
     * Unpins the item at [slotIndex] and, if it is a [Item.Group], places it directly at
     * [targetDrawerIndex] in the drawer below.
     */
    fun unpinSlotToDrawerIndex(
        panel: ReconciledPanel,
        slotIndex: Int,
        targetDrawerIndex: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        if (slotIndex !in slots.indices) return slots to panel.drawerGroups
        val item = slots[slotIndex] ?: return slots to panel.drawerGroups
        slots[slotIndex] = null
        if (item !is Item.Group) {
            return slots to panel.drawerGroups
        }
        val items = panel.drawerItems.toMutableList()
        items.removeAll { it is Item.Group && it.id == item.id }
        val clampedTarget = targetDrawerIndex.coerceIn(0, items.size)
        items.add(clampedTarget, item.copy(drawerPosition = clampedTarget))

        val updatedGroups = items.mapIndexedNotNull { idx, entry ->
            if (entry is Item.Group) {
                if (entry.id == item.id || entry.drawerPosition != null) {
                    entry.copy(drawerPosition = idx)
                } else {
                    entry
                }
            } else {
                null
            }
        }
        return slots to updatedGroups
    }

    /**
     * Removes the item at pinned [slotIndex] (leaving an empty `null` slot) and returns it to the
     * alphabetical drawer below (preserving it in [drawerGroups] if it is a Group).
     */
    fun unpinSlot(
        panel: ReconciledPanel,
        slotIndex: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        if (slotIndex !in slots.indices) return slots to panel.drawerGroups
        val item = slots[slotIndex] ?: return slots to panel.drawerGroups
        slots[slotIndex] = null
        val drawerGroups = panel.drawerGroups.toMutableList()
        if (item is Item.Group && drawerGroups.none { it.id == item.id }) {
            drawerGroups += item
        }
        return slots to drawerGroups
    }

    /**
     * Merges a dragged [Item.App] (from pinned [fromPinnedSlot] or drawer) onto a pinned
     * [targetSlot] containing either an [Item.App] (creating a new Group) or an [Item.Group]
     * (appending into it).
     */
    fun groupIntoPinnedSlot(
        panel: ReconciledPanel,
        draggedApp: Item.App,
        fromPinnedSlot: Int?,
        targetSlot: Int,
        groupId: String = UUID.randomUUID().toString(),
        defaultName: String = DEFAULT_GROUP_NAME,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        if (targetSlot !in slots.indices || targetSlot == fromPinnedSlot) {
            return slots to panel.drawerGroups
        }
        val target = slots[targetSlot] ?: return slots to panel.drawerGroups
        val merged: Item.Group = when (target) {
            is Item.App -> {
                if (target.key == draggedApp.key) return slots to panel.drawerGroups
                Item.Group(
                    id = groupId,
                    name = defaultName,
                    apps = listOf(target.key, draggedApp.key),
                    anchorKey = target.key,
                )
            }

            is Item.Group -> {
                val updatedApps = if (draggedApp.key in target.apps) target.apps
                else target.apps + draggedApp.key
                target.copy(apps = updatedApps)
            }
        }
        if (fromPinnedSlot != null && fromPinnedSlot in slots.indices) {
            slots[fromPinnedSlot] = null
        }
        slots[targetSlot] = merged
        return slots to panel.drawerGroups
    }

    /**
     * Merges a dragged [Item.App] (from pinned [fromPinnedSlot] or drawer) onto a drawer
     * [targetItem] ([Item.App] or [Item.Group]), storing the resulting group in [drawerGroups].
     */
    fun groupIntoDrawerItem(
        panel: ReconciledPanel,
        draggedApp: Item.App,
        fromPinnedSlot: Int?,
        targetItem: Item,
        groupId: String = UUID.randomUUID().toString(),
        defaultName: String = DEFAULT_GROUP_NAME,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        val drawerGroups = panel.drawerGroups.toMutableList()

        when (targetItem) {
            is Item.App -> {
                if (targetItem.key == draggedApp.key) return slots to drawerGroups
                drawerGroups += Item.Group(
                    id = groupId,
                    name = defaultName,
                    apps = listOf(targetItem.key, draggedApp.key),
                    anchorKey = targetItem.key,
                )
            }

            is Item.Group -> {
                val idx = drawerGroups.indexOfFirst { it.id == targetItem.id }
                if (idx == -1) return slots to drawerGroups
                val updatedApps = if (draggedApp.key in targetItem.apps) targetItem.apps
                else targetItem.apps + draggedApp.key
                drawerGroups[idx] = targetItem.copy(apps = updatedApps)
            }
        }

        if (fromPinnedSlot != null && fromPinnedSlot in slots.indices) {
            slots[fromPinnedSlot] = null
        }
        return slots to drawerGroups
    }

    /**
     * Inserts [appKey] into group [groupId] (whether in pinned slots or drawer groups) at
     * [insertIndex], clearing [fromPinnedSlot] if dragged from a pinned slot.
     */
    fun insertAppIntoGroup(
        panel: ReconciledPanel,
        groupId: String,
        appKey: ComponentKey,
        fromPinnedSlot: Int? = null,
        insertIndex: Int? = null,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        val drawerGroups = panel.drawerGroups.toMutableList()

        val pinnedIdx = slots.indexOfFirst { it is Item.Group && it.id == groupId }
        if (pinnedIdx != -1) {
            val group = slots[pinnedIdx] as Item.Group
            val updated = group.apps.filterNot { it == appKey }.toMutableList()
            val pos = (insertIndex ?: updated.size).coerceIn(0, updated.size)
            updated.add(pos, appKey)
            slots[pinnedIdx] = group.copy(apps = updated)
            if (fromPinnedSlot != null && fromPinnedSlot in slots.indices && fromPinnedSlot != pinnedIdx) {
                slots[fromPinnedSlot] = null
            }
            return slots to drawerGroups
        }

        val drawerIdx = drawerGroups.indexOfFirst { it.id == groupId }
        if (drawerIdx != -1) {
            val group = drawerGroups[drawerIdx]
            val updated = group.apps.filterNot { it == appKey }.toMutableList()
            val pos = (insertIndex ?: updated.size).coerceIn(0, updated.size)
            updated.add(pos, appKey)
            drawerGroups[drawerIdx] = group.copy(apps = updated)
            if (fromPinnedSlot != null && fromPinnedSlot in slots.indices) {
                slots[fromPinnedSlot] = null
            }
        }
        return slots to drawerGroups
    }

    /**
     * Reorders apps inside group [groupId] (pinned or drawer).
     */
    fun reorderInGroup(
        panel: ReconciledPanel,
        groupId: String,
        fromIndex: Int,
        toIndex: Int,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        val drawerGroups = panel.drawerGroups.toMutableList()

        fun reorder(group: Item.Group): Item.Group {
            if (fromIndex !in group.apps.indices) return group
            val clamped = toIndex.coerceIn(0, group.apps.lastIndex)
            if (fromIndex == clamped) return group
            val list = group.apps.toMutableList()
            val moved = list.removeAt(fromIndex)
            list.add(clamped, moved)
            return group.copy(apps = list)
        }

        val pinnedIdx = slots.indexOfFirst { it is Item.Group && it.id == groupId }
        if (pinnedIdx != -1) {
            slots[pinnedIdx] = reorder(slots[pinnedIdx] as Item.Group)
            return slots to drawerGroups
        }
        val drawerIdx = drawerGroups.indexOfFirst { it.id == groupId }
        if (drawerIdx != -1) {
            drawerGroups[drawerIdx] = reorder(drawerGroups[drawerIdx])
        }
        return slots to drawerGroups
    }

    /**
     * Renames group [groupId] (pinned or drawer). Blank names clear the group label.
     */
    fun renameGroup(
        panel: ReconciledPanel,
        groupId: String,
        newName: String,
    ): Pair<List<Item?>, List<Item.Group>> {
        val sanitized = newName.trim()
        val slots = panel.pinnedSlots.toMutableList()
        val drawerGroups = panel.drawerGroups.toMutableList()

        val pinnedIdx = slots.indexOfFirst { it is Item.Group && it.id == groupId }
        if (pinnedIdx != -1) {
            val group = slots[pinnedIdx] as Item.Group
            if (group.name != sanitized) {
                slots[pinnedIdx] = group.copy(name = sanitized)
            }
            return slots to drawerGroups
        }
        val drawerIdx = drawerGroups.indexOfFirst { it.id == groupId }
        if (drawerIdx != -1) {
            val group = drawerGroups[drawerIdx]
            if (group.name != sanitized) {
                drawerGroups[drawerIdx] = group.copy(name = sanitized)
            }
        }
        return slots to drawerGroups
    }

    /**
     * Removes [appKey] from group [groupId] (dissolving the group if only 1 app remains).
     * If [targetPinnedSlot] is provided, places the removed app into that pinned slot;
     * otherwise the removed app returns to its alphabetical slot in the drawer below.
     */
    fun removeAppFromGroup(
        panel: ReconciledPanel,
        groupId: String,
        appKey: ComponentKey,
        targetPinnedSlot: Int? = null,
    ): Pair<List<Item?>, List<Item.Group>> {
        val slots = panel.pinnedSlots.toMutableList()
        val drawerGroups = panel.drawerGroups.toMutableList()

        val pinnedIdx = slots.indexOfFirst { it is Item.Group && it.id == groupId }
        if (pinnedIdx != -1) {
            val group = slots[pinnedIdx] as Item.Group
            if (appKey !in group.apps) return slots to drawerGroups
            val remaining = group.apps.filterNot { it == appKey }
            slots[pinnedIdx] = when (remaining.size) {
                0 -> null
                1 -> Item.App(remaining.first())
                else -> group.copy(apps = remaining)
            }
        } else {
            val drawerIdx = drawerGroups.indexOfFirst { it.id == groupId }
            if (drawerIdx == -1) return slots to drawerGroups
            val group = drawerGroups[drawerIdx]
            if (appKey !in group.apps) return slots to drawerGroups
            val remaining = group.apps.filterNot { it == appKey }
            if (remaining.size >= 2) {
                drawerGroups[drawerIdx] = group.copy(apps = remaining)
            } else {
                drawerGroups.removeAt(drawerIdx)
            }
        }

        if (targetPinnedSlot != null && targetPinnedSlot in slots.indices) {
            val intermediate = ReconciledPanel(
                pinnedRows = panel.pinnedRows,
                pinnedSlots = slots,
                drawerItems = drawerGroups,
            )
            return pinDrawerItemToSlot(intermediate, Item.App(appKey), targetPinnedSlot)
        }

        return slots to drawerGroups
    }

    /**
     * Finds a group by [groupId] in either pinned slots or drawer groups.
     */
    fun findGroup(panel: ReconciledPanel, groupId: String): Item.Group? {
        val pinned = panel.pinnedSlots
            .firstOrNull { it is Item.Group && it.id == groupId } as? Item.Group
        if (pinned != null) return pinned
        return panel.drawerItems
            .firstOrNull { it is Item.Group && it.id == groupId } as? Item.Group
    }
}
