package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedPanelOperationsTest {

    private fun key(name: String) = ComponentKey("com.example.$name", "Main", 0L)
    private fun info(name: String, label: String) = AppInfo(key(name), label)

    @Test
    fun reconcile_preservesEmptySlotsSingleInventoryAndSortsDrawerAlphabetically() {
        val alpha = info("a", "Alpha")
        val beta = info("b", "Beta")
        val gamma = info("c", "Gamma")
        val delta = info("d", "Delta")
        val gone = key("gone")

        val reconciled = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(null, Item.App(gamma.key), Item.App(gone), null),
            drawerGroups = emptyList(),
            installedApps = listOf(gamma, delta, alpha, beta),
        )

        // Dock keeps empty gaps at slots 0, 2 (pruned gone), 3, with Gamma pinned at slot 1.
        assertEquals(
            listOf(null, Item.App(gamma.key), null, null),
            reconciled.pinnedSlots,
        )
        // Alphabetical drawer omits Gamma (single inventory) and sorts remaining apps A-Z.
        assertEquals(
            listOf(Item.App(alpha.key), Item.App(beta.key), Item.App(delta.key)),
            reconciled.drawerItems,
        )
    }

    @Test
    fun resizePinnedRows_expandsWithNullsAndPreservesTrimmedGroupsInDrawer() {
        val a = info("a", "Alpha")
        val b = info("b", "Beta")
        val c = info("c", "Gamma")
        val group = Item.Group("g-work", "Work", listOf(b.key, c.key))

        val initial = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(Item.App(a.key), null, null, null),
            drawerGroups = emptyList(),
            installedApps = listOf(a, b, c),
        )

        // Expand from 1 -> 2 rows: adds 4 empty slots.
        val (rows2, expanded) = PinnedPanelOperations.resizePinnedRows(initial, 2)
        assertEquals(2, rows2)
        assertEquals(8, expanded.first.size)
        assertEquals(Item.App(a.key), expanded.first[0])
        assertTrue(expanded.first.drop(1).all { it == null })

        // Put a group on row 2 (slot 5), then shrink back from 2 -> 1 row.
        val slotsWithGroup = expanded.first.toMutableList().apply { this[5] = group }
        val twoRowPanel = PinnedPanelOperations.reconcile(
            pinnedRows = 2,
            pinnedSlots = slotsWithGroup,
            drawerGroups = emptyList(),
            installedApps = listOf(a, b, c),
        )
        val (rows1, shrunk) = PinnedPanelOperations.resizePinnedRows(twoRowPanel, 1)
        assertEquals(1, rows1)
        assertEquals(4, shrunk.first.size)
        assertEquals(listOf(group), shrunk.second)
    }

    @Test
    fun pinUnpinAndMoveSwap_preservesEmptyGapsAndDisplacesCleanly() {
        val a = info("a", "Alpha")
        val b = info("b", "Beta")
        val c = info("c", "Gamma")
        val panel = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(null, null, null, null),
            drawerGroups = emptyList(),
            installedApps = listOf(a, b, c),
        )

        // Pin Gamma to slot 2 (slots 0, 1, 3 stay empty).
        val (slots1, groups1) = PinnedPanelOperations.pinDrawerItemToSlot(panel, Item.App(c.key), 2)
        assertEquals(listOf(null, null, Item.App(c.key), null), slots1)

        // Move pinned Gamma from slot 2 to empty slot 0 (vacates slot 2).
        val panel1 = PinnedPanelOperations.reconcile(1, slots1, groups1, listOf(a, b, c))
        val (slots2, groups2) = PinnedPanelOperations.moveOrSwapPinned(panel1, fromSlot = 2, toSlot = 0)
        assertEquals(listOf(Item.App(c.key), null, null, null), slots2)

        // Pin Alpha onto occupied slot 0 -> Gamma shifts to nearest empty slot 1.
        val panel2 = PinnedPanelOperations.reconcile(1, slots2, groups2, listOf(a, b, c))
        val (slots3, groups3) = PinnedPanelOperations.pinDrawerItemToSlot(panel2, Item.App(a.key), 0)
        assertEquals(listOf(Item.App(a.key), Item.App(c.key), null, null), slots3)

        // Unpin slot 0 -> leaves slot 0 empty and Alpha returns to alphabetical drawer.
        val panel3 = PinnedPanelOperations.reconcile(1, slots3, groups3, listOf(a, b, c))
        val (slots4, groups4) = PinnedPanelOperations.unpinSlot(panel3, 0)
        val finalPanel = PinnedPanelOperations.reconcile(1, slots4, groups4, listOf(a, b, c))
        assertNull(finalPanel.pinnedSlots[0])
        assertEquals(Item.App(c.key), finalPanel.pinnedSlots[1])
        assertEquals(listOf(Item.App(a.key), Item.App(b.key)), finalPanel.drawerItems)
    }

    @Test
    fun groupingAndDissolving_worksInBothPinnedAndDrawerZones() {
        val a = info("a", "Alpha")
        val b = info("b", "Beta")
        val c = info("c", "Gamma")
        val panel = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(Item.App(a.key), null, null, null),
            drawerGroups = emptyList(),
            installedApps = listOf(a, b, c),
        )

        // Drag drawer Beta onto pinned Alpha -> creates pinned group at slot 0.
        val (slots1, groups1) = PinnedPanelOperations.groupIntoPinnedSlot(
            panel = panel,
            draggedApp = Item.App(b.key),
            fromPinnedSlot = null,
            targetSlot = 0,
            groupId = "g-pinned",
            defaultName = "Top",
        )
        val panel1 = PinnedPanelOperations.reconcile(1, slots1, groups1, listOf(a, b, c))
        assertEquals(Item.Group("g-pinned", "Top", listOf(a.key, b.key), anchorKey = a.key), panel1.pinnedSlots[0])
        assertEquals(listOf(Item.App(c.key)), panel1.drawerItems)

        // Remove Beta from pinned group back to drawer -> pinned group dissolves to Alpha at slot 0.
        val (slots2, groups2) = PinnedPanelOperations.removeAppFromGroup(
            panel = panel1,
            groupId = "g-pinned",
            appKey = b.key,
            targetPinnedSlot = null,
        )
        val panel2 = PinnedPanelOperations.reconcile(1, slots2, groups2, listOf(a, b, c))
        assertEquals(Item.App(a.key), panel2.pinnedSlots[0])
        assertEquals(listOf(Item.App(b.key), Item.App(c.key)), panel2.drawerItems)
    }

    @Test
    fun unnamedDrawerGroups_areAllowedAndSortByFirstAppLabel() {
        val alpha = info("a", "Alpha")
        val chrome = info("c", "Chrome")
        val firefox = info("f", "Firefox")
        val zeta = info("z", "Zeta")

        val unnamedGroup = Item.Group("g-browsers", "", listOf(chrome.key, firefox.key))
        val reconciled = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(null, null, null, null),
            drawerGroups = listOf(unnamedGroup),
            installedApps = listOf(zeta, firefox, alpha, chrome),
        )

        assertEquals(
            listOf(Item.App(alpha.key), unnamedGroup, Item.App(zeta.key)),
            reconciled.drawerItems,
        )

        // Clearing an existing group's name persists as empty string.
        val (_, clearedGroups) = PinnedPanelOperations.renameGroup(reconciled, "g-browsers", "   ")
        assertEquals("", clearedGroups.first().name)
    }

    @Test
    fun drawerGroup_staysAnchoredAtTargetAppSlotInsteadOfMovingToG() {
        val alpha = info("a", "Alpha")
        val camera = info("c", "Camera")
        val gallery = info("g", "Gallery")
        val notes = info("n", "Notes")
        val whatsapp = info("w", "WhatsApp")
        val zeta = info("z", "Zeta")
        val allApps = listOf(alpha, camera, gallery, notes, whatsapp, zeta)

        val initial = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(null, null, null, null),
            drawerGroups = emptyList(),
            installedApps = allApps,
        )

        // Drop Alpha onto WhatsApp -> new group named "Group" must stay in WhatsApp's slot (not 'G').
        val (slots1, groups1) = PinnedPanelOperations.groupIntoDrawerItem(
            panel = initial,
            draggedApp = Item.App(alpha.key),
            fromPinnedSlot = null,
            targetItem = Item.App(whatsapp.key),
            groupId = "g-wa",
            defaultName = "Group",
        )
        val afterCreate = PinnedPanelOperations.reconcile(1, slots1, groups1, allApps)
        val createdGroup = afterCreate.drawerGroups.single()
        assertEquals(whatsapp.key, createdGroup.anchorKey)
        assertEquals(
            listOf(
                Item.App(camera.key),
                Item.App(gallery.key),
                Item.App(notes.key),
                createdGroup,
                Item.App(zeta.key),
            ),
            afterCreate.drawerItems,
        )

        // Reordering apps inside the group (Alpha first) still keeps it anchored at WhatsApp's slot.
        val (slots2, groups2) = PinnedPanelOperations.reorderInGroup(afterCreate, "g-wa", 0, 1)
        val afterReorder = PinnedPanelOperations.reconcile(1, slots2, groups2, allApps)
        assertEquals(3, afterReorder.drawerItems.indexOfFirst { it is Item.Group })

        // Renaming the group still keeps it anchored at WhatsApp's slot.
        val (slots3, groups3) = PinnedPanelOperations.renameGroup(afterReorder, "g-wa", "Chat")
        val afterRename = PinnedPanelOperations.reconcile(1, slots3, groups3, allApps)
        assertEquals(3, afterRename.drawerItems.indexOfFirst { it is Item.Group })
    }

    @Test
    fun showPinnedInDrawer_keepsPinnedAppsVisibleInAlphabeticalDrawerWithoutDuplicatingInPinned() {
        val alpha = info("a", "Alpha")
        val beta = info("b", "Beta")
        val gamma = info("c", "Gamma")
        val allApps = listOf(alpha, beta, gamma)

        // Default (showPinnedInDrawer = false): Alpha is omitted below.
        val singleInventory = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(Item.App(alpha.key), null, null, null),
            drawerGroups = emptyList(),
            installedApps = allApps,
            showPinnedInDrawer = false,
        )
        assertEquals(listOf(Item.App(beta.key), Item.App(gamma.key)), singleInventory.drawerItems)

        // showPinnedInDrawer = true: Alpha stays pinned at slot 0 AND appears A-Z below.
        val duplicated = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(Item.App(alpha.key), null, null, null),
            drawerGroups = emptyList(),
            installedApps = allApps,
            showPinnedInDrawer = true,
        )
        assertEquals(listOf(Item.App(alpha.key), null, null, null), duplicated.pinnedSlots)
        assertEquals(
            listOf(Item.App(alpha.key), Item.App(beta.key), Item.App(gamma.key)),
            duplicated.drawerItems,
        )

        // Pinning Alpha from drawer to slot 2 moves it cleanly instead of duplicating in pinnedSlots.
        val (rePinnedSlots, _) = PinnedPanelOperations.pinDrawerItemToSlot(
            panel = duplicated,
            item = Item.App(alpha.key),
            targetSlot = 2,
        )
        assertEquals(listOf(null, null, Item.App(alpha.key), null), rePinnedSlots)
    }

    @Test
    fun moveDrawerGroup_andUnpinGroupToDrawerIndex_persistExactDrawerPositions() {
        val alpha = info("a", "Alpha")
        val beta = info("b", "Beta")
        val gamma = info("c", "Gamma")
        val notes = info("n", "Notes")
        val whatsapp = info("w", "WhatsApp")
        val zeta = info("z", "Zeta")
        val allApps = listOf(alpha, beta, gamma, notes, whatsapp, zeta)

        val initial = PinnedPanelOperations.reconcile(
            pinnedRows = 1,
            pinnedSlots = listOf(null, null, null, null),
            drawerGroups = emptyList(),
            installedApps = allApps,
        )

        // Create group on WhatsApp (anchors at index 3: Beta, Gamma, Notes, [Group], Zeta)
        val (slots1, groups1) = PinnedPanelOperations.groupIntoDrawerItem(
            panel = initial,
            draggedApp = Item.App(alpha.key),
            fromPinnedSlot = null,
            targetItem = Item.App(whatsapp.key),
            groupId = "g-wa",
            defaultName = "Chat",
        )
        val createdPanel = PinnedPanelOperations.reconcile(1, slots1, groups1, allApps)
        assertEquals(3, createdPanel.drawerItems.indexOfFirst { it is Item.Group })

        // Move the drawer group to index 0 (very top of drawer)
        val (slots2, groups2) = PinnedPanelOperations.moveDrawerGroup(createdPanel, "g-wa", 0)
        val movedTop = PinnedPanelOperations.reconcile(1, slots2, groups2, allApps)
        assertEquals(0, movedTop.drawerItems.indexOfFirst { it is Item.Group })
        assertEquals(0, movedTop.drawerGroups.single().drawerPosition)

        // Move the drawer group to index 2 (between Gamma and Notes)
        val (slots3, groups3) = PinnedPanelOperations.moveDrawerGroup(movedTop, "g-wa", 2)
        val movedMid = PinnedPanelOperations.reconcile(1, slots3, groups3, allApps)
        assertEquals(2, movedMid.drawerItems.indexOfFirst { it is Item.Group })
        assertEquals(
            listOf(Item.App(beta.key), Item.App(gamma.key)),
            movedMid.drawerItems.take(2),
        )

        // Pin the group to slot 0, then unpin directly to drawer index 1
        val (pinnedSlots, pinnedGroups) = PinnedPanelOperations.pinDrawerItemToSlot(
            movedMid,
            movedMid.drawerGroups.single(),
            targetSlot = 0,
        )
        val pinnedPanel = PinnedPanelOperations.reconcile(1, pinnedSlots, pinnedGroups, allApps)
        val (unpinnedSlots, unpinnedGroups) = PinnedPanelOperations.unpinSlotToDrawerIndex(
            pinnedPanel,
            slotIndex = 0,
            targetDrawerIndex = 1,
        )
        val afterUnpin = PinnedPanelOperations.reconcile(1, unpinnedSlots, unpinnedGroups, allApps)
        assertNull(afterUnpin.pinnedSlots[0])
        assertEquals(1, afterUnpin.drawerItems.indexOfFirst { it is Item.Group })
    }
}
