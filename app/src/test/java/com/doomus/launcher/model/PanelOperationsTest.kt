package com.doomus.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelOperationsTest {

    private fun key(name: String, user: Long = 0L) =
        ComponentKey("com.example.$name", "com.example.$name.Main", user)

    private fun info(name: String, label: String, user: Long = 0L) =
        AppInfo(key(name, user), label)

    @Test
    fun reconcilePanelItems_prunesUninstalledDissolvesSingleAppGroupsAndAppendsNewApps() {
        val a = info("a", "Alpha")
        val b = info("b", "Beta")
        val c = info("c", "Gamma")
        val d = info("d", "Delta")
        val e = info("e", "Epsilon")
        val removed = key("removed")

        val persisted = listOf(
            Item.App(c.key),
            Item.App(removed),
            Item.Group("g-dissolve", "Solo", listOf(b.key, removed)),
            Item.Group("g-keep", "Keep", listOf(d.key, a.key, a.key)),
            Item.Group("g-empty", "Empty", listOf(removed)),
            Item.App(c.key), // duplicate
        )

        val installed = listOf(a, b, d, e, c)
        val reconciled = PanelOperations.reconcilePanelItems(persisted, installed)

        assertEquals(
            listOf(
                Item.App(c.key),
                Item.App(b.key),
                Item.Group("g-keep", "Keep", listOf(d.key, a.key)),
                Item.App(e.key),
            ),
            reconciled,
        )
    }

    @Test
    fun moveItem_reordersForwardAndBackwardAndClampsBounds() {
        val items = listOf(
            Item.App(key("a")),
            Item.App(key("b")),
            Item.App(key("c")),
            Item.App(key("d")),
        )

        assertEquals(
            listOf(items[1], items[2], items[0], items[3]),
            PanelOperations.moveItem(items, fromIndex = 0, toIndex = 2),
        )
        assertEquals(
            listOf(items[0], items[3], items[1], items[2]),
            PanelOperations.moveItem(items, fromIndex = 3, toIndex = 1),
        )
        assertEquals(
            listOf(items[1], items[2], items[3], items[0]),
            PanelOperations.moveItem(items, fromIndex = 0, toIndex = 99),
        )
    }

    @Test
    fun createGroup_mergesTwoAppsAndRejectsNestingGroups() {
        val a = Item.App(key("a"))
        val b = Item.App(key("b"))
        val c = Item.App(key("c"))
        val items = listOf(a, b, c)

        val grouped = PanelOperations.createGroup(
            items = items,
            draggedIndex = 2,
            targetIndex = 0,
            groupId = "g1",
            defaultName = "Social",
        )

        assertEquals(
            listOf(
                Item.Group("g1", "Social", listOf(a.key, c.key)),
                b,
            ),
            grouped,
        )

        // Dragging a group onto an app must not nest groups.
        assertEquals(
            grouped,
            PanelOperations.createGroup(grouped, draggedIndex = 0, targetIndex = 1, groupId = "g2"),
        )
    }

    @Test
    fun addAndInsertAppIntoGroup_movesAppWithoutDuplicates() {
        val a = key("a")
        val b = key("b")
        val c = key("c")
        val items = listOf(
            Item.Group("g1", "Tools", listOf(a, b)),
            Item.App(c),
        )

        val added = PanelOperations.addAppToGroup(items, draggedIndex = 1, groupIndex = 0)
        assertEquals(listOf(Item.Group("g1", "Tools", listOf(a, b, c))), added)

        val insertedAtFront = PanelOperations.insertAppIntoGroup(
            items = items,
            groupId = "g1",
            appKey = c,
            insertIndex = 0,
        )
        assertEquals(listOf(Item.Group("g1", "Tools", listOf(c, a, b))), insertedAtFront)
    }

    @Test
    fun removeAppFromGroup_keepsGroupWhenTwoRemainAndDissolvesWhenOneRemains() {
        val a = key("a")
        val b = key("b")
        val c = key("c")
        val initial = listOf(
            Item.Group("g1", "Media", listOf(a, b, c)),
        )

        val afterFirstRemoval = PanelOperations.removeAppFromGroup(
            items = initial,
            groupId = "g1",
            appKey = c,
            insertAtPanelIndex = 1,
        )
        assertEquals(
            listOf(
                Item.Group("g1", "Media", listOf(a, b)),
                Item.App(c),
            ),
            afterFirstRemoval,
        )

        val afterSecondRemoval = PanelOperations.removeAppFromGroup(
            items = afterFirstRemoval,
            groupId = "g1",
            appKey = b,
            insertAtPanelIndex = 2,
        )
        assertEquals(
            listOf(
                Item.App(a),
                Item.App(c),
                Item.App(b),
            ),
            afterSecondRemoval,
        )
    }

    @Test
    fun reorderInGroupAndRenameGroup_updatesGroupCleanly() {
        val a = key("a")
        val b = key("b")
        val c = key("c")
        val items = listOf(Item.Group("g1", "Old", listOf(a, b, c)))

        val reordered = PanelOperations.reorderInGroup(items, "g1", fromIndex = 2, toIndex = 0)
        assertEquals(listOf(c, a, b), (reordered.first() as Item.Group).apps)

        val renamed = PanelOperations.renameGroup(reordered, "g1", "  Work  ")
        assertEquals("Work", (renamed.first() as Item.Group).name)

        val blankFallback = PanelOperations.renameGroup(renamed, "g1", "   ")
        assertEquals(PanelOperations.DEFAULT_GROUP_NAME, (blankFallback.first() as Item.Group).name)
    }

    @Test
    fun filterApps_prioritizesPrefixThenContainsThenPackageMatch() {
        val apps = listOf(
            info("mail.client", "Super Mail"),
            info("map.nav", "Maps"),
            info("chat.messenger", "Messaging"),
            info("notes.app", "Notes"),
            info("helper.maps", "Helper"),
        )

        val results = PanelOperations.filterApps(apps, "map")
        assertEquals(listOf("Maps", "Helper"), results.map { it.label })

        val mailResults = PanelOperations.filterApps(apps, "m")
        assertEquals(listOf("Maps", "Messaging", "Super Mail", "Helper"), mailResults.map { it.label })

        // "Notes" (com.example.notes.app) must not match "m" from "com."
        assertTrue(mailResults.none { it.label == "Notes" })

        assertTrue(PanelOperations.filterApps(apps, "zzzz").isEmpty())
    }
}
