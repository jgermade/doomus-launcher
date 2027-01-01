package com.doomus.launcher.ui

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.AppSource
import com.doomus.launcher.data.LauncherLayoutSerializer
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.data.PackageChangeEvent
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.Placement
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherControllerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeAppSource(
        initial: List<AppInfo>,
    ) : AppSource {
        val installed = initial.associateBy { it.key }.toMutableMap()
        val events = MutableSharedFlow<PackageChangeEvent>(extraBufferCapacity = 8)

        override fun loadAllApps(): List<AppInfo> = installed.values.toList()
        override fun loadAppsForPackage(packageName: String, userSerial: Long): List<AppInfo> =
            installed.values.filter {
                it.key.packageName == packageName && it.key.userSerial == userSerial
            }

        override fun launchApp(key: ComponentKey): Boolean = true
        override fun observePackageChanges(): Flow<PackageChangeEvent> = events
    }

    private fun app(name: String, label: String) =
        AppInfo(ComponentKey("com.example.$name", "Main", 0L), label)

    @Test
    fun panelMutations_createRenameDissolveGroupsAndPersistToDataStore() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val alpha = app("a", "Alpha")
        val beta = app("b", "Beta")
        val gamma = app("c", "Gamma")

        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(alpha, beta, gamma)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutFile = tempFolder.newFile("controller_layout.json")
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { layoutFile },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()

        // Wait until reconciled apps arrive in uiState.
        val initial = controller.uiState.first { it.panelItems.size == 3 }
        assertEquals(
            listOf(Item.App(alpha.key), Item.App(beta.key), Item.App(gamma.key)),
            initial.panelItems,
        )

        // Create a group by dropping Gamma onto Alpha.
        controller.createGroup(draggedIndex = 2, targetIndex = 0)
        runCurrent()
        val afterGroup = controller.uiState.first { it.panelItems.firstOrNull() is Item.Group }
        val group = afterGroup.panelItems.first() as Item.Group
        assertEquals(listOf(alpha.key, gamma.key), group.apps)

        // Open and rename the group.
        controller.openGroup(group.id)
        controller.renameGroup(group.id, "Favorites")
        runCurrent()
        val afterRename = controller.uiState.first {
            (it.panelItems.firstOrNull() as? Item.Group)?.name == "Favorites"
        }
        assertEquals(group.id, afterRename.openGroupId)

        // Removing one of two apps dissolves the group and automatically clears openGroupId.
        controller.removeAppFromGroup(group.id, gamma.key, insertAtPanelIndex = 1)
        runCurrent()
        val afterDissolve = controller.uiState.first { it.panelItems.size == 3 }
        assertNull(afterDissolve.openGroupId)
        assertTrue(afterDissolve.panelItems.none { it is Item.Group })

        // Verify persisted order in DataStore matches.
        assertEquals(afterDissolve.panelItems, layoutRepo.layout.first().panelItems)
    }

    @Test
    fun searchQuery_filtersInstalledAppsWithoutMutatingPanelOrder() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val notes = app("notes", "Notes")
        val camera = app("camera", "Camera")

        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(notes, camera)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("search_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()
        controller.uiState.first { it.panelItems.size == 2 }

        controller.openSearch()
        runCurrent()
        val opened = controller.uiState.first { it.isSearchActive }
        assertEquals(2, opened.searchResults.size)

        controller.setSearchQuery("cam")
        runCurrent()
        val state = controller.uiState.first { it.searchQuery == "cam" }
        assertEquals(listOf(camera), state.searchResults)
        assertEquals(2, state.panelItems.size)

        controller.closeSearch()
        runCurrent()
        val closed = controller.uiState.first { !it.isSearchActive }
        assertEquals("", closed.searchQuery)
        assertTrue(closed.searchResults.isEmpty())
    }

    @Test
    fun desktopOperations_addMoveAndRemoveWithoutAffectingPanelItems() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val alpha = app("a", "Alpha")
        val beta = app("b", "Beta")

        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(alpha, beta)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("desktop_controller_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()
        controller.uiState.first { it.panelItems.size == 2 }

        // Place shortcut on page 0.
        controller.addDesktopShortcut(
            item = Item.App(alpha.key),
            desiredPlacement = Placement(page = 0, x = 1, y = 2, width = 1, height = 1),
        )
        runCurrent()
        val afterAdd = controller.uiState.first { it.desktopItems.size == 1 }
        assertEquals(
            DesktopItem.Shortcut(Item.App(alpha.key), Placement(0, 1, 2, 1, 1)),
            afterAdd.desktopItems.first(),
        )

        // Move shortcut to page 1.
        controller.moveDesktopItem(
            index = 0,
            desiredPlacement = Placement(page = 1, x = 2, y = 3, width = 1, height = 1),
        )
        runCurrent()
        val afterMove = controller.uiState.first {
            it.desktopItems.firstOrNull()?.placement?.page == 1
        }
        assertEquals(Placement(1, 2, 3, 1, 1), afterMove.desktopItems.first().placement)

        // Remove from desktop: panel must still retain all apps.
        controller.removeDesktopItem(0)
        runCurrent()
        val afterRemove = controller.uiState.first { it.desktopItems.isEmpty() }
        assertEquals(2, afterRemove.panelItems.size)
        assertTrue(layoutRepo.layout.first().desktopItems.isEmpty())
    }
}
