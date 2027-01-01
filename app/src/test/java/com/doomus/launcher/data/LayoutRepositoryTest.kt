package com.doomus.launcher.data

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.doomus.launcher.model.ComponentKey
import com.doomus.launcher.model.DesktopItem
import com.doomus.launcher.model.Item
import com.doomus.launcher.model.LauncherLayout
import com.doomus.launcher.model.Placement
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LayoutRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun key(name: String) = ComponentKey("com.example.$name", "Main", 0L)

    @Test
    fun setPanelItems_persistsToDiskAndReloadsAcrossDataStoreInstances() = runTest {
        val file = tempFolder.newFile("layout.json")
        val firstStore = DataStoreFactory.create(
            serializer = LauncherLayoutSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val repo1 = LayoutRepository(firstStore)

        val expected = listOf(
            Item.App(key("phone")),
            Item.Group("grp-1", "Social", listOf(key("chat"), key("mail"))),
            Item.App(key("browser")),
        )
        val expectedDesktop = listOf(
            DesktopItem.Shortcut(
                item = Item.App(key("phone")),
                placement = Placement(page = 0, x = 0, y = 0, width = 1, height = 1),
            ),
            DesktopItem.Widget(
                appWidgetId = 12,
                placement = Placement(page = 1, x = 0, y = 1, width = 4, height = 2),
            ),
        )
        repo1.setPanelItems(expected)
        repo1.setDesktopItems(expectedDesktop)

        val persisted = repo1.layout.first()
        assertEquals(expected, persisted.panelItems)
        assertEquals(expectedDesktop, persisted.desktopItems)

        // Read back through a fresh serializer read from disk.
        val reloaded = file.inputStream().use { LauncherLayoutSerializer.readFrom(it) }
        assertEquals(expected, reloaded.panelItems)
        assertEquals(expectedDesktop, reloaded.desktopItems)
    }

    @Test
    fun corruptedFile_recoversToEmptyDefaultLayout() = runTest {
        val file = tempFolder.newFile("corrupt_layout.json")
        file.writeText("{not-valid-json")

        val store = DataStoreFactory.create(
            serializer = LauncherLayoutSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { LauncherLayout() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val repo = LayoutRepository(store)

        assertEquals(LauncherLayout(), repo.layout.first())
    }
}
