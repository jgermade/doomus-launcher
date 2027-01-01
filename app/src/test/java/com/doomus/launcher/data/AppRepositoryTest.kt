package com.doomus.launcher.data

import com.doomus.launcher.model.AppInfo
import com.doomus.launcher.model.ComponentKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppRepositoryTest {

    private class FakeAppSource(
        initialApps: List<AppInfo>,
    ) : AppSource {
        val installed = linkedMapOf<ComponentKey, AppInfo>().apply {
            for (app in initialApps) put(app.key, app)
        }
        val events = MutableSharedFlow<PackageChangeEvent>(extraBufferCapacity = 16)
        val launched = mutableListOf<ComponentKey>()
        var failNextLaunch = false

        override fun loadAllApps(): List<AppInfo> = installed.values.toList()

        override fun loadAppsForPackage(packageName: String, userSerial: Long): List<AppInfo> =
            installed.values.filter {
                it.key.packageName == packageName && it.key.userSerial == userSerial
            }

        override fun launchApp(key: ComponentKey): Boolean {
            if (failNextLaunch) {
                failNextLaunch = false
                return false
            }
            launched += key
            return true
        }

        override fun observePackageChanges(): Flow<PackageChangeEvent> = events
    }

    private fun app(pkg: String, label: String, cls: String = "Main", user: Long = 0L) =
        AppInfo(ComponentKey(pkg, cls, user), label)

    @Test
    fun initialLoad_sortsAppsCaseInsensitivelyByLabel() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val source = FakeAppSource(
            listOf(
                app("com.example.z", "Zebra"),
                app("com.example.a", "alpha"),
                app("com.example.b", "Beta"),
            ),
        )

        val repo = AppRepository(
            appSource = source,
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        runCurrent()

        assertEquals(
            listOf("alpha", "Beta", "Zebra"),
            repo.apps.value.map { it.label },
        )
    }

    @Test
    fun packageInstallUpdateAndUninstall_syncAppsAndInvalidateIcons() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val camera = app("com.example.camera", "Camera")
        val workCamera = app("com.example.camera", "Camera", user = 10L)
        val source = FakeAppSource(listOf(camera, workCamera))
        val invalidated = mutableListOf<Pair<String, Long>>()

        val repo = AppRepository(
            appSource = source,
            onPackageInvalidated = { pkg, user -> invalidated += pkg to user },
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        runCurrent()

        // Install a new package
        val browser = app("com.example.browser", "Browser")
        source.installed[browser.key] = browser
        source.events.emit(PackageChangeEvent.Added("com.example.browser", 0L))
        runCurrent()

        assertEquals(
            listOf(browser, camera, workCamera),
            repo.apps.value,
        )
        assertEquals(listOf("com.example.browser" to 0L), invalidated)

        // Update an existing package label
        val renamedCamera = camera.copy(label = "Pro Camera")
        source.installed[camera.key] = renamedCamera
        source.events.emit(PackageChangeEvent.Changed("com.example.camera", 0L))
        runCurrent()

        assertEquals(
            listOf(browser, workCamera, renamedCamera),
            repo.apps.value,
        )

        // Uninstall personal camera; work profile camera must remain untouched
        source.installed.remove(camera.key)
        source.events.emit(PackageChangeEvent.Removed("com.example.camera", 0L))
        runCurrent()

        assertEquals(listOf(browser, workCamera), repo.apps.value)
        assertEquals(
            listOf(
                "com.example.browser" to 0L,
                "com.example.camera" to 0L,
                "com.example.camera" to 0L,
            ),
            invalidated,
        )
    }

    @Test
    fun packagesAvailableAndUnavailable_updatesMultiplePackages() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val a = app("com.example.a", "App A")
        val b = app("com.example.b", "App B")
        val source = FakeAppSource(listOf(a, b))

        val repo = AppRepository(
            appSource = source,
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        runCurrent()
        assertEquals(listOf(a, b), repo.apps.value)

        source.installed.remove(a.key)
        source.installed.remove(b.key)
        source.events.emit(
            PackageChangeEvent.PackagesUnavailable(
                packageNames = listOf("com.example.a", "com.example.b"),
                userSerial = 0L,
            ),
        )
        runCurrent()
        assertTrue(repo.apps.value.isEmpty())

        source.installed[a.key] = a
        source.events.emit(
            PackageChangeEvent.PackagesAvailable(
                packageNames = listOf("com.example.a"),
                userSerial = 0L,
            ),
        )
        runCurrent()
        assertEquals(listOf(a), repo.apps.value)
    }

    @Test
    fun launch_delegatesToAppSource() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val notes = app("com.example.notes", "Notes")
        val source = FakeAppSource(listOf(notes))

        val repo = AppRepository(
            appSource = source,
            scope = backgroundScope,
            ioDispatcher = dispatcher,
        )
        runCurrent()

        assertTrue(repo.launch(notes.key))
        assertEquals(listOf(notes.key), source.launched)

        source.failNextLaunch = true
        assertFalse(repo.launch(notes.key))
    }
}
