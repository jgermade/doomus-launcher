package com.doomus.launcher.data

import com.doomus.launcher.model.ComponentKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCacheTest {

    private fun key(pkg: String, cls: String = "Main", user: Long = 0L) =
        ComponentKey(pkg, cls, user)

    @Test
    fun getOrLoad_cachesIconAndServesSubsequentReadsFromMemory() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val loadCount = AtomicInteger(0)
        val cache = IconCache(
            loader = IconLoader { key, density ->
                loadCount.incrementAndGet()
                "${key.packageName}@$density"
            },
            initialDensityDpi = 420,
            ioDispatcher = dispatcher,
        )

        val appKey = key("com.example.one")
        assertNull(cache.getCached(appKey))

        val first = cache.getOrLoad(appKey)
        val second = cache.getOrLoad(appKey)

        assertEquals("com.example.one@420", first)
        assertEquals("com.example.one@420", second)
        assertEquals("com.example.one@420", cache.getCached(appKey))
        assertEquals(1, loadCount.get())
    }

    @Test
    fun lruEviction_evictsLeastRecentlyAccessedEntry() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cache = IconCache(
            loader = IconLoader { key, _ -> key.packageName },
            initialDensityDpi = 320,
            maxEntries = 2,
            ioDispatcher = dispatcher,
        )

        val a = key("com.example.a")
        val b = key("com.example.b")
        val c = key("com.example.c")

        cache.getOrLoad(a)
        cache.getOrLoad(b)
        // Touch `a` so `b` becomes least recently used.
        assertEquals("com.example.a", cache.getCached(a))
        cache.getOrLoad(c)

        assertEquals(2, cache.size)
        assertEquals("com.example.a", cache.getCached(a))
        assertNull(cache.getCached(b))
        assertEquals("com.example.c", cache.getCached(c))
    }

    @Test
    fun invalidatePackage_evictsOnlyMatchingPackageAndUserSerial() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cache = IconCache(
            loader = IconLoader { key, _ -> "${key.packageName}:${key.className}:${key.userSerial}" },
            initialDensityDpi = 420,
            ioDispatcher = dispatcher,
        )

        val personalA = key("com.example.app", "Main", user = 0L)
        val personalB = key("com.example.app", "Settings", user = 0L)
        val workA = key("com.example.app", "Main", user = 10L)
        val other = key("com.example.other", "Main", user = 0L)

        cache.preload(listOf(personalA, personalB, workA, other))
        val versionBefore = cache.version.value

        cache.invalidatePackage("com.example.app", userSerial = 0L)

        assertNull(cache.getCached(personalA))
        assertNull(cache.getCached(personalB))
        assertEquals("com.example.app:Main:10", cache.getCached(workA))
        assertEquals("com.example.other:Main:0", cache.getCached(other))
        assertTrue(cache.version.value > versionBefore)
    }

    @Test
    fun updateDensity_clearsCacheAndReloadsWithNewDensity() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cache = IconCache(
            loader = IconLoader { key, density -> "${key.packageName}@$density" },
            initialDensityDpi = 320,
            ioDispatcher = dispatcher,
        )

        val app = key("com.example.app")
        assertEquals("com.example.app@320", cache.getOrLoad(app))
        val versionBefore = cache.version.value

        cache.updateDensity(480)

        assertNull(cache.getCached(app))
        assertTrue(cache.version.value > versionBefore)
        assertEquals("com.example.app@480", cache.getOrLoad(app))
    }

    @Test
    fun concurrentLoads_forSameKeyAreDeduplicated() = runTest {
        val loadCount = AtomicInteger(0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)

        val cache = IconCache(
            loader = IconLoader { key, _ ->
                loadCount.incrementAndGet()
                started.countDown()
                release.await(2, TimeUnit.SECONDS)
                "icon:${key.packageName}"
            },
            initialDensityDpi = 420,
            ioDispatcher = Dispatchers.IO,
        )

        val app = key("com.example.shared")
        val first = async(Dispatchers.Default) { cache.getOrLoad(app) }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        val second = async(Dispatchers.Default) { cache.getOrLoad(app) }
        release.countDown()

        val results = awaitAll(first, second)
        assertEquals(listOf("icon:com.example.shared", "icon:com.example.shared"), results)
        assertEquals(1, loadCount.get())
    }

    @Test
    fun nullLoadResult_isNotCached() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var shouldReturnValue = false
        val cache = IconCache(
            loader = IconLoader { key, _ -> if (shouldReturnValue) key.packageName else null },
            initialDensityDpi = 420,
            ioDispatcher = dispatcher,
        )

        val app = key("com.example.transient")
        assertNull(cache.getOrLoad(app))
        assertNull(cache.getCached(app))

        shouldReturnValue = true
        assertEquals("com.example.transient", cache.getOrLoad(app))
        assertEquals("com.example.transient", cache.getCached(app))
    }
}
