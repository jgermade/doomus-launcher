package com.doomus.launcher.ui

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.doomus.launcher.data.AppRepository
import com.doomus.launcher.data.AppSource
import com.doomus.launcher.data.LauncherLayoutSerializer
import com.doomus.launcher.data.LayoutRepository
import com.doomus.launcher.data.PackageChangeEvent
import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.AppShortcutItem
import com.doomus.launcher.model.AppearanceSettings
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.CustomIconSpec
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.PackageUserKey
import com.doomus.launcher.model.Placement
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        private val uninstallablePackages: Set<String> = emptySet(),
        private val shortcutsByPackage: Map<String, List<AppShortcutItem>> = emptyMap(),
    ) : AppSource {
        val installed = initial.associateBy { it.key }.toMutableMap()
        val events = MutableSharedFlow<PackageChangeEvent>(extraBufferCapacity = 8)
        val openedInfoKeys = mutableListOf<ComponentKey>()
        val uninstalledKeys = mutableListOf<ComponentKey>()
        val launchedShortcuts = mutableListOf<AppShortcutItem>()

        override fun loadAllApps(): List<AppInfo> = installed.values.toList()
        override fun loadAppsForPackage(packageName: String, userSerial: Long): List<AppInfo> =
            installed.values.filter {
                it.key.packageName == packageName && it.key.userSerial == userSerial
            }

        override fun launchApp(key: ComponentKey): Boolean = true
        override fun observePackageChanges(): Flow<PackageChangeEvent> = events

        override fun openAppInfo(key: ComponentKey): Boolean {
            openedInfoKeys += key
            return true
        }

        override fun canUninstall(key: ComponentKey): Boolean =
            key.packageName in uninstallablePackages

        override fun uninstallApp(key: ComponentKey): Boolean {
            if (!canUninstall(key)) return false
            uninstalledKeys += key
            return true
        }

        override fun loadAppShortcuts(key: ComponentKey, maxCount: Int): List<AppShortcutItem> =
            shortcutsByPackage[key.packageName].orEmpty().take(maxCount)

        override fun launchAppShortcut(shortcut: AppShortcutItem): Boolean {
            launchedShortcuts += shortcut
            return true
        }
    }

    private fun app(name: String, label: String, userSerial: Long = 0L) =
        AppInfo(ComponentKey("com.example.$name", "Main", userSerial), label)

    @Test
    fun pinnedZoneAndDivider_pinGroupRenameDissolveAndPersistToDataStore() = runTest {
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

        // Initially: 1 empty dock row (4 nulls, no Half detent) and all 3 apps sorted A-Z in drawer.
        val initial = controller.uiState.first { it.drawerItems.size == 3 }
        assertEquals(1, initial.pinnedRows)
        assertFalse(initial.hasHalfDetent)
        assertEquals(listOf(null, null, null, null), initial.pinnedSlots)
        assertEquals(
            listOf(Item.App(alpha.key), Item.App(beta.key), Item.App(gamma.key)),
            initial.drawerItems,
        )

        // Drag divider to 2 pinned rows -> enables Half detent and provides 8 empty slots.
        controller.setPinnedRows(2)
        runCurrent()
        val resized = controller.uiState.first { it.pinnedRows == 2 }
        assertTrue(resized.hasHalfDetent)
        assertEquals(8, resized.pinnedSlots.size)

        // Pin Alpha into slot 2 -> removed from alphabetical drawer below.
        controller.pinDrawerItemToSlot(Item.App(alpha.key), targetSlot = 2)
        runCurrent()
        val afterPin = controller.uiState.first { it.pinnedSlots[2] == Item.App(alpha.key) }
        assertEquals(listOf(Item.App(beta.key), Item.App(gamma.key)), afterPin.drawerItems)

        // Merge Gamma from drawer onto pinned Alpha at slot 2 -> creates pinned group.
        controller.groupIntoPinnedSlot(
            draggedApp = Item.App(gamma.key),
            fromPinnedSlot = null,
            targetSlot = 2,
        )
        runCurrent()
        val afterGroup = controller.uiState.first { it.pinnedSlots[2] is Item.Group }
        val group = afterGroup.pinnedSlots[2] as Item.Group
        assertEquals(listOf(alpha.key, gamma.key), group.apps)
        assertEquals(listOf(Item.App(beta.key)), afterGroup.drawerItems)

        // Open and rename the group.
        controller.openGroup(group.id)
        controller.renameGroup(group.id, "Favorites")
        runCurrent()
        val afterRename = controller.uiState.first {
            (it.pinnedSlots[2] as? Item.Group)?.name == "Favorites"
        }
        assertEquals(group.id, afterRename.openGroupId)

        // Removing Gamma back to drawer dissolves the group -> Alpha stays in slot 2, openGroupId clears.
        controller.removeAppFromGroup(group.id, gamma.key, targetPinnedSlot = null)
        runCurrent()
        val afterDissolve = controller.uiState.first { it.pinnedSlots[2] == Item.App(alpha.key) }
        assertNull(afterDissolve.openGroupId)
        assertEquals(listOf(Item.App(beta.key), Item.App(gamma.key)), afterDissolve.drawerItems)

        // Verify DataStore persisted both pinnedRows and pinnedSlots.
        val persisted = layoutRepo.layout.first()
        assertEquals(2, persisted.pinnedRows)
        assertEquals(afterDissolve.pinnedSlots, persisted.pinnedSlots)
    }

    @Test
    fun searchQuery_filtersInstalledAppsWithoutMutatingPinnedOrDrawerLayout() = runTest {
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
        controller.uiState.first { it.drawerItems.size == 2 }

        controller.openSearch()
        runCurrent()
        val opened = controller.uiState.first { it.isSearchActive }
        assertEquals(2, opened.searchResults.size)

        controller.setSearchQuery("cam")
        runCurrent()
        val state = controller.uiState.first { it.searchQuery == "cam" }
        assertEquals(listOf(camera), state.searchResults)
        assertEquals(2, state.drawerItems.size)

        controller.closeSearch()
        runCurrent()
        val closed = controller.uiState.first { !it.isSearchActive }
        assertEquals("", closed.searchQuery)
        assertTrue(closed.searchResults.isEmpty())
    }

    @Test
    fun desktopOperations_addMoveAndRemoveWithoutAffectingPanelInventory() = runTest {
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
        controller.uiState.first { it.drawerItems.size == 2 }

        // Place shortcut on row 6 after screen measures 7 drawer-sized rows.
        controller.setDesktopRows(7)
        runCurrent()
        val resizedGrid = controller.uiState.first { it.desktopGrid.rows == 7 }
        assertEquals(7, resizedGrid.desktopGrid.rows)

        controller.addDesktopShortcut(
            item = Item.App(alpha.key),
            desiredPlacement = Placement(page = 0, x = 1, y = 6, width = 1, height = 1),
        )
        runCurrent()
        val afterAdd = controller.uiState.first { it.desktopItems.size == 1 }
        assertEquals(
            DesktopItem.Shortcut(Item.App(alpha.key), Placement(0, 1, 6, 1, 1)),
            afterAdd.desktopItems.first(),
        )

        controller.moveDesktopItem(
            index = 0,
            desiredPlacement = Placement(page = 1, x = 2, y = 3, width = 1, height = 1),
        )
        runCurrent()
        val afterMove = controller.uiState.first {
            it.desktopItems.firstOrNull()?.placement?.page == 1
        }
        assertEquals(Placement(1, 2, 3, 1, 1), afterMove.desktopItems.first().placement)

        controller.removeDesktopItem(0)
        runCurrent()
        val afterRemove = controller.uiState.first { it.desktopItems.isEmpty() }
        assertEquals(2, afterRemove.drawerItems.size)
        assertTrue(layoutRepo.layout.first().desktopItems.isEmpty())
    }

    @Test
    fun workProfileToggle_switchesDrawerBetweenPersonalAndWorkWhilePreservingPinnedSlots() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val personalMail = app("mail", "Mail", userSerial = 0L)
        val personalNotes = app("notes", "Notes", userSerial = 0L)
        val workSlack = app("slack", "Slack", userSerial = 10L)
        val workMail = app("mail", "Mail", userSerial = 10L)

        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(personalMail, personalNotes, workSlack, workMail)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("work_profile_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()

        val initial = controller.uiState.first { it.hasWorkProfile }
        assertEquals(AppProfileFilter.Personal, initial.activeProfile)
        assertEquals(
            listOf(Item.App(personalMail.key), Item.App(personalNotes.key)),
            initial.drawerItems,
        )

        // Pin a personal app to slot 0, then toggle to Work profile.
        controller.pinDrawerItemToSlot(Item.App(personalMail.key), targetSlot = 0)
        runCurrent()
        controller.toggleWorkProfile()
        runCurrent()

        val workState = controller.uiState.first { it.activeProfile == AppProfileFilter.Work }
        assertEquals(Item.App(personalMail.key), workState.pinnedSlots[0])
        assertEquals(
            listOf(Item.App(workMail.key), Item.App(workSlack.key)),
            workState.drawerItems,
        )

        // Toggle back to Personal profile.
        controller.toggleWorkProfile()
        runCurrent()
        val backToPersonal = controller.uiState.first { it.activeProfile == AppProfileFilter.Personal }
        assertEquals(listOf(Item.App(personalNotes.key)), backToPersonal.drawerItems)
    }

    @Test
    fun desktopWidgets_addResizeRemoveAndPruneAlwaysFreeWidgetIds() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val alpha = app("a", "Alpha")
        val deletedIds = mutableListOf<Int>()

        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(alpha)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("widgets_controller_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
            onWidgetDeleted = { deletedIds += it },
        )
        runCurrent()
        controller.uiState.first { it.drawerItems.size == 1 }

        // Add two widgets
        controller.addDesktopWidget(42, Placement(0, 0, 0, 2, 2))
        runCurrent()
        controller.addDesktopWidget(43, Placement(0, 2, 0, 2, 2))
        runCurrent()
        val withTwo = controller.uiState.first { it.desktopItems.size == 2 }
        assertEquals(
            DesktopItem.Widget(42, Placement(0, 0, 0, 2, 2)),
            withTwo.desktopItems[0],
        )

        // Resize widget 42 vertically to 2x3
        controller.resizeDesktopWidget(0, Placement(0, 0, 0, 2, 3))
        runCurrent()
        val afterResize = controller.uiState.first { it.desktopItems[0].placement.height == 3 }
        assertEquals(Placement(0, 0, 0, 2, 3), afterResize.desktopItems[0].placement)

        // Removing widget 42 must trigger onWidgetDeleted(42)
        controller.removeDesktopWidgetById(42)
        runCurrent()
        controller.uiState.first { it.desktopItems.size == 1 }
        assertEquals(listOf(42), deletedIds)

        // Pruning invalid widget IDs removes 43 and triggers onWidgetDeleted(43)
        controller.pruneInvalidWidgets(validWidgetIds = emptySet())
        runCurrent()
        val afterPrune = controller.uiState.first { it.desktopItems.isEmpty() }
        assertTrue(afterPrune.desktopItems.isEmpty())
        assertEquals(listOf(42, 43), deletedIds)
    }

    @Test
    fun contextMenuActions_openInfoUninstallShortcutsAndPinToFirstFreeSlot() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val notes = app("notes", "Notes")
        val settings = app("settings", "Settings")
        val newNoteShortcut = AppShortcutItem(
            id = "new_note",
            packageName = notes.key.packageName,
            userSerial = 0L,
            label = "New note",
        )
        val fakeSource = FakeAppSource(
            initial = listOf(notes, settings),
            uninstallablePackages = setOf(notes.key.packageName),
            shortcutsByPackage = mapOf(notes.key.packageName to listOf(newNoteShortcut)),
        )
        val appRepo = AppRepository(
            appSource = fakeSource,
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("context_menu_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()
        controller.uiState.first { it.drawerItems.size == 2 }

        assertTrue(controller.canUninstall(notes.key))
        assertFalse(controller.canUninstall(settings.key))
        assertTrue(controller.openAppInfo(notes.key))
        assertTrue(controller.uninstallApp(notes.key))
        assertFalse(controller.uninstallApp(settings.key))
        assertEquals(listOf(notes.key), fakeSource.openedInfoKeys)
        assertEquals(listOf(notes.key), fakeSource.uninstalledKeys)

        val shortcuts = controller.loadAppShortcuts(notes.key)
        assertEquals(listOf(newNoteShortcut), shortcuts)
        assertTrue(controller.launchAppShortcut(newNoteShortcut))
        assertEquals(listOf(newNoteShortcut), fakeSource.launchedShortcuts)

        // Pin to first free dock slot (slot 0)
        assertEquals(0, controller.firstFreePinnedSlot())
        assertTrue(controller.pinToFirstFreeSlot(Item.App(notes.key)))
        runCurrent()
        val afterPin = controller.uiState.first { it.pinnedSlots[0] == Item.App(notes.key) }
        assertEquals(1, controller.firstFreePinnedSlot())
        assertEquals(listOf(Item.App(settings.key)), afterPin.drawerItems)
    }

    @Test
    fun appearanceSettings_updatesGridColumnsColorsTransparencyAndPersists() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val alpha = app("a", "Alpha")
        val appRepo = AppRepository(
            appSource = FakeAppSource(listOf(alpha)),
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        val layoutRepo = LayoutRepository(
            DataStoreFactory.create(
                serializer = LauncherLayoutSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
                scope = backgroundScope,
                produceFile = { tempFolder.newFile("appearance_controller_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
        )
        runCurrent()
        val initial = controller.uiState.first { it.drawerItems.size == 1 }
        assertEquals(4, initial.desktopGrid.columns)
        assertEquals(4, initial.pinnedSlots.size)

        controller.updateAppearance {
            it.withPanelBgColor(0xFFF4F6FAL)
                .withOverlayBgColor(0xFFF0F4FAL)
                .withWidgetBgColor(0xE6F4F6FAL)
                .copy(
                    gridColumns = 5,
                    iconSizeDp = 46,
                    labelSizeSp = 11,
                    accentColor = 0xFF34D399L,
                    panelAlpha = 0.65f,
                    overlayAlpha = 0.40f,
                    overlayBlurDp = 12f,
                    largeDockWithoutLabels = true,
                )
        }
        runCurrent()
        val updated = controller.uiState.first { it.appearance.gridColumns == 5 }
        assertEquals(0xFFF4F6FAL, updated.appearance.panelBgColor)
        assertEquals(AppearanceSettings.DEFAULT_DARK_TEXT_COLOR, updated.appearance.panelTextColor)
        assertEquals(0xFFF0F4FAL, updated.appearance.overlayBgColor)
        assertEquals(AppearanceSettings.DEFAULT_DARK_TEXT_COLOR, updated.appearance.overlayTextColor)
        assertEquals(0xE6F4F6FAL, updated.appearance.widgetBgColor)
        assertEquals(AppearanceSettings.DEFAULT_DARK_TEXT_COLOR, updated.appearance.widgetTextColor)
        assertEquals(5, updated.desktopGrid.columns)
        assertEquals(5, updated.pinnedSlots.size)
        assertEquals(46, updated.appearance.iconSizeDp)
        assertTrue(updated.appearance.largeDockWithoutLabels)
        assertEquals(0xFF34D399L, updated.appearance.accentColor)
        assertEquals(0.65f, updated.appearance.panelAlpha, 0.001f)
        assertEquals(0.40f, updated.appearance.overlayAlpha, 0.001f)
        assertEquals(12f, updated.appearance.overlayBlurDp, 0.001f)
        assertEquals(updated.appearance, layoutRepo.layout.first().appearance)

        controller.resetAppearance()
        runCurrent()
        val reset = controller.uiState.first { it.appearance.gridColumns == 4 }
        assertEquals(AppearanceSettings.DEFAULT_PANEL_BG_COLOR, reset.appearance.panelBgColor)
        assertEquals(AppearanceSettings.DEFAULT_PANEL_TEXT_COLOR, reset.appearance.panelTextColor)
        assertEquals(AppearanceSettings.DEFAULT_WIDGET_BG_COLOR, reset.appearance.widgetBgColor)
        assertEquals(AppearanceSettings.DEFAULT_WIDGET_TEXT_COLOR, reset.appearance.widgetTextColor)
        assertEquals(4, reset.desktopGrid.columns)
        assertEquals(4, reset.pinnedSlots.size)

        // General settings: collapseToDockOnReturn & tapDesktopToOpenHalf default true, showPinnedInDrawer defaults false.
        assertTrue(reset.general.collapseToDockOnReturn)
        assertFalse(reset.general.showPinnedInDrawer)
        assertTrue(reset.general.tapDesktopToOpenHalf)
        controller.pinDrawerItemToSlot(Item.App(alpha.key), targetSlot = 0)
        runCurrent()
        val pinnedHidden = controller.uiState.first { it.pinnedSlots[0] == Item.App(alpha.key) }
        assertTrue(pinnedHidden.drawerItems.isEmpty())

        controller.updateGeneralSettings {
            it.copy(
                collapseToDockOnReturn = false,
                showPinnedInDrawer = true,
                tapDesktopToOpenHalf = false,
            )
        }
        runCurrent()
        val updatedGeneral = controller.uiState.first {
            !it.general.collapseToDockOnReturn &&
                it.general.showPinnedInDrawer &&
                !it.general.tapDesktopToOpenHalf
        }
        assertFalse(updatedGeneral.general.collapseToDockOnReturn)
        assertTrue(updatedGeneral.general.showPinnedInDrawer)
        assertFalse(updatedGeneral.general.tapDesktopToOpenHalf)
        assertEquals(listOf(Item.App(alpha.key)), updatedGeneral.drawerItems)
        assertFalse(layoutRepo.layout.first().general.collapseToDockOnReturn)
        assertTrue(layoutRepo.layout.first().general.showPinnedInDrawer)
        assertFalse(layoutRepo.layout.first().general.tapDesktopToOpenHalf)
    }

    @Test
    fun notificationDots_andBackupRestore_workEndToEndAndFreeReplacedWidgets() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val alpha = app("a", "Alpha")
        val beta = app("b", "Beta")
        val badges = MutableStateFlow<Map<PackageUserKey, Int>>(emptyMap())
        val deletedWidgets = mutableListOf<Int>()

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
                produceFile = { tempFolder.newFile("phase4_controller_layout.json") },
            ),
        )
        val controller = LauncherController(
            appRepository = appRepo,
            layoutRepository = layoutRepo,
            scope = backgroundScope,
            onWidgetDeleted = { deletedWidgets += it },
            notificationCounts = badges,
        )
        runCurrent()
        controller.uiState.first { it.drawerItems.size == 2 }

        // Notification dot shows on app and on any group containing that app.
        badges.value = mapOf(PackageUserKey(alpha.key.packageName, 0L) to 3)
        runCurrent()
        val withBadge = controller.uiState.first { it.notificationCounts.isNotEmpty() }
        assertTrue(withBadge.hasNotification(Item.App(alpha.key)))
        assertFalse(withBadge.hasNotification(Item.App(beta.key)))
        assertTrue(withBadge.hasNotification(Item.Group("g", "G", listOf(beta.key, alpha.key))))

        // Disabling notification dots hides all dots immediately.
        controller.updateGeneralSettings { it.copy(showNotificationDots = false) }
        runCurrent()
        val dotsOff = controller.uiState.first { !it.general.showNotificationDots }
        assertFalse(dotsOff.hasNotification(Item.App(alpha.key)))

        // Customize appearance + pin Alpha + place a clock widget, export backup JSON,
        // then mutate state & add a different widget.
        controller.updateAppearance {
            it.copy(gridColumns = 5, accentColor = 0xFFF472B6L, iconPackPackage = "com.pack.icons")
        }
        controller.pinDrawerItemToSlot(Item.App(alpha.key), targetSlot = 1)
        controller.setCustomIcon(alpha.key, CustomIconSpec.Monochrome)
        val clockPlacement = Placement(0, 1, 0, 2, 1)
        controller.addDesktopWidget(42, clockPlacement)
        runCurrent()
        controller.uiState.first {
            it.appearance.gridColumns == 5 &&
                it.pinnedSlots[1] == Item.App(alpha.key) &&
                it.customIcons[alpha.key.storageKey()] == CustomIconSpec.Monochrome &&
                it.desktopItems.any { d -> d is DesktopItem.Widget && d.appWidgetId == 42 }
        }
        val clockProvider = ComponentKey(
            packageName = "com.doomus.launcher",
            className = "com.doomus.launcher.widgets.DoomusClockWidgetProvider",
            userSerial = 0L,
        )
        val exportedJson = controller.exportLayoutJson { id ->
            if (id == 42) clockProvider else null
        }

        controller.resetAppearance()
        controller.setCustomIcon(alpha.key, null)
        controller.removeDesktopWidgetById(42)
        runCurrent()
        controller.uiState.first {
            it.appearance.gridColumns == 4 &&
                it.customIcons.isEmpty() &&
                it.desktopItems.isEmpty()
        }
        controller.addDesktopWidget(77, Placement(0, 0, 0, 2, 1))
        runCurrent()
        controller.uiState.first {
            it.desktopItems.any { d -> d is DesktopItem.Widget && d.appWidgetId == 77 }
        }

        // Restoring backup restores grid/accent/iconPack/pinnedSlots/customIcons, deletes widget #77,
        // and returns the backed-up widget entries for host re-binding.
        val importResult = controller.importLayoutJson(exportedJson)
        assertTrue(importResult.isSuccess)
        val widgetsToRestore = importResult.getOrThrow()
        assertEquals(1, widgetsToRestore.size)
        assertEquals(clockProvider.packageName, widgetsToRestore[0].providerPackage)
        assertEquals(clockProvider.className, widgetsToRestore[0].providerClass)
        assertEquals(clockPlacement, widgetsToRestore[0].placement)

        // Simulate host re-binding the restored widget under a new allocated ID #105.
        controller.addRestoredDesktopWidget(105, widgetsToRestore[0].placement)
        runCurrent()
        val restored = controller.uiState.first {
            it.appearance.gridColumns == 5 &&
                it.appearance.iconPackPackage == "com.pack.icons" &&
                it.desktopItems.any { d -> d is DesktopItem.Widget && d.appWidgetId == 105 }
        }
        assertEquals(0xFFF472B6L, restored.appearance.accentColor)
        assertEquals(Item.App(alpha.key), restored.pinnedSlots[1])
        assertEquals(CustomIconSpec.Monochrome, restored.customIcons[alpha.key.storageKey()])
        assertEquals(
            listOf(DesktopItem.Widget(105, clockPlacement)),
            restored.desktopItems,
        )
        assertEquals(listOf(42, 77), deletedWidgets)
    }
}
